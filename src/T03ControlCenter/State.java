package T03ControlCenter;

import java.util.ArrayList;

public record State(
    boolean Fire,
    boolean[] KeysOn,
    boolean[] Stopped,
    int[] CabinLocation,
    int[] CabinDirection,
    ArrayList<Integer> UpRequests,
    ArrayList<Integer> DownRequests,
    ArrayList<CabinRequestStruct> CabinRequests
) {
    private static final State INITIAL = new State(
        false,
            new boolean[] {false, false, false, false},
            new boolean[] {true, true, true, true},
            new int[] {1, 1, 1, 1},
            new int[] {2, 2, 2, 2},
            new ArrayList<Integer>(),
            new ArrayList<Integer>(),
            new ArrayList<CabinRequestStruct>()
    );

    public static State initial() {
        return INITIAL;
    }
}
