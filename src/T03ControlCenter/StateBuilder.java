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
    private final ArrayList<CabinRequestStruct> CabinRequests = new ArrayList<CabinRequestStruct>();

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

    public void AddUpRequest(int floorNum) {
        UpRequests.add(floorNum);
    }

    public void AddDownRequest(int floorNum) {
        DownRequests.add(floorNum);
    }

    public void AddCabinRequest(int elevator, int floorNum) {
        CabinRequests.add(new CabinRequestStruct(elevator, floorNum));
    }

    public State BuildNewState() {
        return new State(Fire, Keys.clone(), Stopped.clone(), CabinLocation.clone(), CabinDirection.clone(),
                (ArrayList<Integer>) UpRequests.clone(), (ArrayList<Integer>) DownRequests.clone(), (ArrayList<CabinRequestStruct>) CabinRequests.clone());
    }
}
