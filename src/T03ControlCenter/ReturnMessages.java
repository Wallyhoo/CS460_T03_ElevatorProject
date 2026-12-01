package T03ControlCenter;

public sealed interface ReturnMessages {
    record GOTO(int ElevatorNum, int FloorNum) implements ReturnMessages {}

    record ServiceFloor(int ElevatorNum, int FloorNum) implements ReturnMessages {}

    record ClearRequest(int FloorNum, int Direction) implements ReturnMessages {}

    record ClearButtons(int ElevatorNum, int ButtonNum) implements ReturnMessages {}

    record DoorCommand(int ElevatorNum, boolean Open) implements ReturnMessages {}
}
