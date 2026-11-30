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
            if (s == last) { Thread.sleep(10); continue; }
            HandleRequestQueues(s, last);
            last = s;

            for (int i = 0; i < numElevators; i++) {
                if (s.KeysOn()[i]) {
                    if (s.Stopped()[i]) ServeAndAdvance(s, i);
                    System.out.println("Key in Elevator " + i);
                }
                else if (s.Fire()) {
                    elevatorQueues.get(i).clear();
                    for (int f = 1; f <= 10; f++) outgoing.send(new ReturnMessages.ClearButtons(i, f));
                    outgoing.send(new ReturnMessages.ServiceFloor(i, 1));
                    System.out.println("Fire detected, sending all elevators to first floor");
                }
                else if (s.Stopped()[i]) {
                    ServeAndAdvance(s, i);
                }
            }
            if (s.Fire()) {
                for (int f : s.UpRequests()) outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_UP));
                for (int f : s.DownRequests()) outgoing.send(new ReturnMessages.ClearRequest(f, Message.DIR_DOWN));}
        }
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

    private void ServeAndAdvance(State s, int i) {
        int cur = s.CabinLocation()[i];
        SortedSet<Integer> q = elevatorQueues.get(i);

        if (q.remove(cur)) {
            outgoing.send(new ReturnMessages.ClearButtons(i, cur));
            if (s.UpRequests().contains(cur))   outgoing.send(new ReturnMessages.ClearRequest(cur, Message.DIR_UP));
            if (s.DownRequests().contains(cur)) outgoing.send(new ReturnMessages.ClearRequest(cur, Message.DIR_DOWN));}

        SortedSet<Integer> above = q.tailSet(cur + 1), below = q.headSet(cur);
        Integer next = null;
        if (s.CabinDirection()[i] == Message.DIR_DOWN) {
            if (!below.isEmpty()) {
                next = below.last();
            } else if (!above.isEmpty()) {
                next = above.first();
            }
        } else {
            if (!above.isEmpty()) {
                next = above.first();
            } else if (!below.isEmpty()) {
                next = below.last();
            }
        }

        if (next != null) outgoing.send(new ReturnMessages.ServiceFloor(i, next));
        System.out.println("Elevator " + i + " is servicing floor " + next);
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
