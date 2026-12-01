package T03ControlCenter;

import Utilities.Message;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

public class ControlCenterManager {
    LatestState state;
    private final OutgoingMessages outgoing;

    final int numElevators = 4;
    List<SortedSet<Integer>> elevatorQueues = new ArrayList<>();

    private enum Phase {
        IDLE,
        OPENING,
        OPEN,
        CLOSING,
        TRAVELLING
    }

    private final Phase[] phases = {
            Phase.IDLE,
            Phase.IDLE,
            Phase.IDLE,
            Phase.IDLE
    };

    private final int[] targets = new int[4];
    private final long[] openedAt = new long[4];

    private static final long HOLD_TIME_MS = 3000;


    public ControlCenterManager(LatestState state, OutgoingMessages outgoing) {
        this.state = state;
        this.outgoing = outgoing;

        for (int i = 0; i < numElevators; i++) {
            elevatorQueues.add(new TreeSet<>());
        }
    }

    public void run() throws InterruptedException {

        State last = null;

        while (true) {

            State s = state.get();

            // Handle events only when the state changes.
            if (s != last) {

                boolean fireStarted = s.Fire() && (last == null || !last.Fire());

                boolean fireEnded = !s.Fire() && last != null && last.Fire();

                if (fireStarted) {
                    BeginFireRecall(s);
                }

                if (fireEnded) {
                    // Clear button panels:
                    for (int j = 0; j < numElevators; j++) {
                        for (int f = 1; f <= 10; f++) {
                            outgoing.send(new ReturnMessages.ClearButtons(j, f));
                        }
                    }
                    System.out.println("Fire alarm cleared");
                }

                HandleKeysRemoved(s, last);

                if (!s.Fire()) {
                    HandleRequestQueues(s, last);
                } else {
                    DismissHallRequests(s);
                    HandleFireCabinRequests(s, last);
                }

                last = s;
            }

            // Evaluate the state machine continuously.
            for (int i = 0; i < numElevators; i++) {

                if (s.Fire() && !s.KeysOn()[i]) {
                    HandleFireRecall(s, i);
                } else {
                    ServeAndAdvance(s, i);
                }
            }

            Thread.sleep(10);
        }
    }

    private void BeginFireRecall(State s) {
        System.out.println("Fire detected: beginning recall");
        for (int i = 0; i < numElevators; i++) {

            // Preserve the original firefighter key override.
            if (s.KeysOn()[i]) continue;

            // Cancel normal destinations.
            elevatorQueues.get(i).clear();
            // Clear outstanding passenger requests.
            for (int f = 1; f <= 10; f++) {
                outgoing.send(new ReturnMessages.ClearButtons(i, f));
            }

            // Recall elevator to floor 1.
            elevatorQueues.get(i).add(1);

            // Override a pending departure, but not an active trip.
            if (phases[i] == Phase.CLOSING) {
                targets[i] = 1;
            }
        }

        // Clear hallway requests.
        for (int f : s.UpRequests()) {
            outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_UP));
        }

        for (int f : s.DownRequests()) {
            outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_DOWN));
        }
    }

    private void HandleFireRecall(State s, int i) {

        SortedSet<Integer> q = elevatorQueues.get(i);

        // Discard normal destinations.
        q.clear();

        // Keep floor 1 as the recall destination.
        q.add(1);

        // If currently closing, override the next destination.
        if (phases[i] == Phase.CLOSING) {
            targets[i] = 1;
        }

        // Already recalled and fully open.
        if (phases[i] == Phase.OPEN && s.Stopped()[i] && s.CabinLocation()[i] == 1 && s.DoorsOpen()[i]) {
            q.clear();
            return;
        }

        // Use the existing door and movement state machine.
        ServeAndAdvance(s, i);
    }

    private void HandleRequestQueues(State s, State prev) {
        if (s.Fire()) return;
        for (int floor : s.UpRequests()) {
            if (prev != null && prev.UpRequests().contains(floor)) continue;
            elevatorQueues.get(GetClosestUpElevator(s, floor)).add(floor);
        }
        for (int floor : s.DownRequests()) {
            if (prev != null && prev.DownRequests().contains(floor)) continue;
            elevatorQueues.get(GetClosestDownElevator(s, floor)).add(floor);
        }
        for (int i = 0; i < numElevators; i++) {
            for (int floor : s.CabinRequests().get(i)) {
                if (prev != null && prev.CabinRequests().get(i).contains(floor)) continue;
                elevatorQueues.get(i).add(floor);
            }
        }
    }

    // During fire mode hall calls are dismissed as soon as they arrive.
    private void DismissHallRequests(State s) {
        for (int f : s.UpRequests()) {
            outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_UP));
        }
        for (int f : s.DownRequests()) {
            outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_DOWN));
        }
    }

    // When a car's key is removed, its floor buttons are cleared and their destinations dropped.
    private void HandleKeysRemoved(State s, State prev) {
        if (prev == null) return;
        for (int i = 0; i < numElevators; i++) {
            if (!prev.KeysOn()[i] || s.KeysOn()[i]) continue;
            for (int floor : s.CabinRequests().get(i)) {
                elevatorQueues.get(i).remove(floor);
            }
            for (int f = 1; f <= 10; f++) {
                outgoing.send(new ReturnMessages.ClearButtons(i, f));
            }
        }
    }

    // During fire mode only a car with the firefighter key in takes cabin calls.
    private void HandleFireCabinRequests(State s, State prev) {
        for (int i = 0; i < numElevators; i++) {
            boolean keyJustTurned = s.KeysOn()[i] && (prev == null || !prev.KeysOn()[i]);
            for (int floor : s.CabinRequests().get(i)) {
                boolean isNew = prev == null || !prev.CabinRequests().get(i).contains(floor);
                if (s.KeysOn()[i]) {
                    if (isNew || keyJustTurned) elevatorQueues.get(i).add(floor);
                } else if (isNew) {
                    // Car buttons do nothing during recall: turn the light back off so it can be pressed again.
                    outgoing.send(new ReturnMessages.ClearButtons(i, floor));
                }
            }
        }
    }

    private void ServeAndAdvance(State s, int i) {

        if (!s.CabinStatusKnown()[i]) return;
        int cur = s.CabinLocation()[i];

        switch (phases[i]) {

            case IDLE -> {
                if (s.Stopped()[i]) {
                    outgoing.send(new ReturnMessages.DoorCommand(i, true));
                    phases[i] = Phase.OPENING;
                }
            }

            case OPENING -> {
                if (s.DoorsOpen()[i]) {
                    openedAt[i] = System.currentTimeMillis();
                    phases[i] = Phase.OPEN;
                }
            }

            case OPEN -> {
                ClearServedRequests(s, i);
                Integer next = SelectNextFloor(s, i);
                if (next == null) return;
                if ((!s.Fire() || s.KeysOn()[i]) && System.currentTimeMillis() - openedAt[i] < HOLD_TIME_MS) return;
                if (s.DoorsObstructed()[i]) return;
                targets[i] = next;
                outgoing.send(new ReturnMessages.DoorCommand(i, false));
                phases[i] = Phase.CLOSING;
            }

            case CLOSING -> {
                if (s.DoorsObstructed()[i]) {
                    outgoing.send(new ReturnMessages.DoorCommand(i, true));
                    phases[i] = Phase.OPENING;
                    return;
                }

                if (s.DoorsClosed()[i]) {
                    outgoing.send(new ReturnMessages.ServiceFloor(i, targets[i]));
                    phases[i] = Phase.TRAVELLING;
                }
            }

            case TRAVELLING -> {
                if (s.Stopped()[i] && cur == targets[i]) {
                    // During fire recall, skip opening at other floors.
                    if (s.Fire() && !s.KeysOn()[i] && cur != 1) {
                        targets[i] = 1;
                        outgoing.send(new ReturnMessages.DoorCommand(i, false));
                        phases[i] = Phase.CLOSING;
                        return;
                    }

                    // Normal arrival or arrival at recall floor.
                    outgoing.send(new ReturnMessages.DoorCommand(i, true));
                    phases[i] = Phase.OPENING;
                }
            }
        }
    }

    private Integer SelectNextFloor(State s, int i) {
        int cur = s.CabinLocation()[i];

        SortedSet<Integer> q = elevatorQueues.get(i);

        SortedSet<Integer> above = q.tailSet(cur + 1);
        SortedSet<Integer> below = q.headSet(cur);

        if (s.CabinDirection()[i] == Message.DIR_DOWN) {
            if (!below.isEmpty()) return below.last();
            if (!above.isEmpty()) return above.first();
        } else {
            if (!above.isEmpty()) return above.first();
            if (!below.isEmpty()) return below.last();
        }

        return null;
    }

    private void ClearServedRequests(State s, int i) {

        int cur = s.CabinLocation()[i];

        if (elevatorQueues.get(i).remove(cur)) {

            outgoing.send(new ReturnMessages.ClearButtons(i, cur));

            if (s.UpRequests().contains(cur)) {
                outgoing.send(new ReturnMessages.ClearRequest(cur, Message.DIR_UP));
            }

            if (s.DownRequests().contains(cur)) {outgoing.send(new ReturnMessages.ClearRequest(cur, Message.DIR_DOWN));
            }
        }
    }

    private int GetClosestUpElevator(State s, int floorNumber) {
        int elevator = -1;
        int shortest = 1000;
        for (int i = 0; i < numElevators; i++) {
            if (s.KeysOn()[i]) continue;
            int dir = s.CabinDirection()[i];
            int difference = floorNumber - s.CabinLocation()[i];
            // Idle, or already going up, and at or below the call
            if ((dir == Message.DIR_IDLE || dir == Message.DIR_UP) && difference >= 0) {
                if (Math.abs(difference) < shortest) { shortest = Math.abs(difference); elevator = i; }
            }
        }
        if (elevator == -1) {
            elevator = GetNearestElevator(s, floorNumber);
        }
        return elevator;
    }

    private int GetClosestDownElevator(State s, int floorNumber) {
        int elevator = -1;
        int shortest = 1000;
        for (int i = 0; i < numElevators; i++) {
            if (s.KeysOn()[i]) continue;
            int dir = s.CabinDirection()[i];
            int difference = s.CabinLocation()[i] - floorNumber;
            // Idle, or already going down, and at or above the call
            if ((dir == Message.DIR_IDLE || dir == Message.DIR_DOWN) && difference >= 0) {
                if (Math.abs(difference) < shortest) { shortest = Math.abs(difference); elevator = i; }
            }
        }
        if (elevator == -1) {
            elevator = GetNearestElevator(s, floorNumber);
        }
        return elevator;
    }

    private int GetNearestElevator(State s, int floorNumber) {
        int elevator = 0;
        int shortest = Integer.MAX_VALUE;
        for (int i = 0; i < numElevators; i++) {
            if (s.KeysOn()[i]) continue;
            int difference = Math.abs(floorNumber - s.CabinLocation()[i]);
            if (difference < shortest) {
                shortest = difference;
                elevator = i;
            }
        }
        return elevator;
    }
}