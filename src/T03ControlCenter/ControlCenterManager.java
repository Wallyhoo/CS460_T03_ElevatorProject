package T03ControlCenter;

public class ControlCenterManager {
    LatestState state;
    private final OutgoingMessages outgoing;

    public ControlCenterManager(LatestState state, OutgoingMessages outgoing) {
        this.state = state;
        this.outgoing = outgoing;
    }

    public void run() throws InterruptedException {
        State last = null;
        while (true) {
            State s = state.get();
            if (s == last) { Thread.sleep(10); continue; }
            last = s;
            // Decide Mode
            // Run mode and make decisions for elevators
        }
    }
}
