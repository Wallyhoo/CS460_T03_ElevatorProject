package T03ControlCenter;

import java.util.ArrayList;

public class StateBuilder {
    private boolean Fire = false;
    private final boolean[] Keys = new boolean[] {false, false, false, false};
    private final boolean[] Stopped = new boolean[] {true, true, true, true};
    private final int[] CabinLocation = new int[] {1, 1, 1, 1};
    private final int[] CabinDirection = new int[] {2, 2, 2, 2};
    private final ArrayList<Integer> UpRequests = new ArrayList<Integer>();
    private final ArrayList<Integer> DownRequests = new ArrayList<Integer>();
    private final ArrayList<ArrayList<Integer>> CabinRequests = new ArrayList<ArrayList<Integer>>();

    public StateBuilder() {
        for (int i = 0; i < 4; i++) {
            CabinRequests.add(new ArrayList<>());
        }
    }

    public void setFire(boolean fire) {
        Fire = fire;
    }

    public void setKey(int elevator, boolean key) {
        Keys[elevator] = key;
    }

    public void AddStopped(int elevator, boolean value) {
        Stopped[elevator] = value;
    }

    public void AddCabinLocation(int elevator, int value) {
        CabinLocation[elevator] = value;
    }

    public void AddCabinDirection(int elevator, int value) {
        CabinDirection[elevator] = value;
    }

    private boolean dirty = true;

    public void AddUpRequest(int floor)   { if (!UpRequests.contains(floor))   { UpRequests.add(floor);   dirty = true; } }

    public void AddDownRequest(int floor) { if (!DownRequests.contains(floor)) { DownRequests.add(floor); dirty = true; } }

    public void AddCabinRequest(int e, int floor) {
        if (!CabinRequests.get(e).contains(floor)) { CabinRequests.get(e).add(floor); dirty = true; }
    }

    public void RemoveHallRequest(int floor, int direction) {
        ArrayList<Integer> list = (direction == 0) ? UpRequests : DownRequests;
        if (list.remove(Integer.valueOf(floor))) dirty = true;
    }
    public void RemoveCabinRequest(int e, int floor) {
        if (CabinRequests.get(e).remove(Integer.valueOf(floor))) dirty = true;
    }
    public boolean isDirty() { return dirty; }

    public State BuildNewState() {
        ArrayList<ArrayList<Integer>> cabinCopy = new ArrayList<>(CabinRequests.size());
        for (ArrayList<Integer> floors : CabinRequests) {
            cabinCopy.add(new ArrayList<>(floors));
        }
        return new State(Fire, Keys.clone(), Stopped.clone(), CabinLocation.clone(), CabinDirection.clone(),
                new ArrayList<>(UpRequests), new ArrayList<>(DownRequests), cabinCopy);
    }
}
