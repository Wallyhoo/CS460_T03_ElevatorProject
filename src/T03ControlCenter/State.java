package T03ControlCenter;

import java.util.ArrayList;

public record State(
    boolean Fire,
    boolean[] KeysOn,
    boolean[] Stopped,
    int[] CabinLocation,
    int[] CabinDirection,
    boolean[] CabinStatusKnown,
    boolean[] DoorsOpen,
    boolean[] DoorsClosed,
    boolean[] DoorsObstructed,
    ArrayList<Integer> UpRequests,
    ArrayList<Integer> DownRequests,
    ArrayList<ArrayList<Integer>> CabinRequests
) {

    private static ArrayList<ArrayList<Integer>> emptyCabinRequests(int n) {
        ArrayList<ArrayList<Integer>> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(new ArrayList<>());
        return list;
    }

    private static final State INITIAL = new State(
        false,
            new boolean[] {false, false, false, false},
            new boolean[] {true, true, true, true},
            new int[] {1, 1, 1, 1},
            new int[] {0, 0, 0, 0},   // Message.DIR_IDLE
            new boolean[] {false, false, false, false},
            new boolean[] {false, false, false, false},
            new boolean[] {false, false, false, false},
            new boolean[] {false, false, false, false},
            new ArrayList<Integer>(),
            new ArrayList<Integer>(),
            emptyCabinRequests(4)
    );

    public static State initial() {
        return INITIAL;
    }
}
