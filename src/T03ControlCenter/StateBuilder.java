package T03ControlCenter;

import Utilities.Message;
import java.util.ArrayList;

public class StateBuilder {
    private boolean Fire = false;
    private final boolean[] Keys = new boolean[] {false, false, false, false};
    private final boolean[] Stopped = new boolean[] {true, true, true, true};
    private final int[] CabinLocation = new int[] {1, 1, 1, 1};
    private final int[] CabinDirection = new int[] {0, 0, 0, 0};   // Message.DIR_IDLE
    private final boolean[] CabinStatusKnown = new boolean[4];
    private final boolean[] DoorsOpen = new boolean[4];
    private final boolean[] DoorsClosed = new boolean[4];
    private final boolean[] DoorsObstructed = new boolean[4];
    private final ArrayList<Integer> UpRequests = new ArrayList<Integer>();
    private final ArrayList<Integer> DownRequests = new ArrayList<Integer>();
    private final ArrayList<ArrayList<Integer>> CabinRequests = new ArrayList<ArrayList<Integer>>();

    public StateBuilder() {
        for (int i = 0; i < 4; i++) {
            CabinRequests.add(new ArrayList<>());
        }
    }

    public void setFire(boolean fire) {
        if (Fire != fire) { Fire = fire; dirty = true; }
    }

    public void setKey(int elevator, boolean key) {
        if (Keys[elevator] != key) { Keys[elevator] = key; dirty = true; }
    }

    public void AddStopped(int elevator, boolean value) {
        if (Stopped[elevator] != value) { Stopped[elevator] = value; dirty = true; }
    }

    public void AddCabinLocation(int elevator, int value) {
        if (CabinLocation[elevator] != value) { CabinLocation[elevator] = value; dirty = true; }
    }

    public void AddCabinDirection(int elevator, int value) {
        if (CabinDirection[elevator] != value) { CabinDirection[elevator] = value; dirty = true; }
    }

    private boolean dirty = true;

    public void AddUpRequest(int floor)   { if (!UpRequests.contains(floor))   { UpRequests.add(floor);   dirty = true; } }

    public void AddDownRequest(int floor) { if (!DownRequests.contains(floor)) { DownRequests.add(floor); dirty = true; } }

    public void AddCabinRequest(int e, int floor) {
        if (!CabinRequests.get(e).contains(floor)) { CabinRequests.get(e).add(floor); dirty = true; }
    }

    public void RemoveHallRequest(int floor, int direction) {
        ArrayList<Integer> list = ((direction == Message.DIR_UP)) ? UpRequests : DownRequests;
        if (list.remove(Integer.valueOf(floor))) dirty = true;
    }
    public void RemoveCabinRequest(int e, int floor) {
        if (CabinRequests.get(e).remove(Integer.valueOf(floor))) dirty = true;
    }
    public boolean isDirty() { return dirty; }

    public State BuildNewState() {
        dirty = false;
        ArrayList<ArrayList<Integer>> cabinCopy = new ArrayList<>(CabinRequests.size());
        for (ArrayList<Integer> floors : CabinRequests) {
            cabinCopy.add(new ArrayList<>(floors));
        }
        return new State(Fire, Keys.clone(), Stopped.clone(), CabinLocation.clone(), CabinDirection.clone(), CabinStatusKnown.clone(),
                DoorsOpen.clone(), DoorsClosed.clone(), DoorsObstructed.clone(), new ArrayList<>(UpRequests), new ArrayList<>(DownRequests), cabinCopy);
    }

    public void ConfirmCabinStatus(int i) {
        if (!CabinStatusKnown[i]) {
            CabinStatusKnown[i] = true;
            dirty = true;
        }
    }

    public void AddDoorStatus(int i, boolean open, boolean closed, boolean obstructed) {
        if (DoorsOpen[i] != open || DoorsClosed[i] != closed || DoorsObstructed[i] != obstructed) {
            DoorsOpen[i] = open;
            DoorsClosed[i] = closed;
            DoorsObstructed[i] = obstructed;

            dirty = true;
        }
    }
}
