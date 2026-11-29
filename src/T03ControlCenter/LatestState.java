package T03ControlCenter;

import java.util.concurrent.atomic.AtomicReference;

public final class LatestState {
    private final AtomicReference<State> current = new AtomicReference<>(State.initial());

    void UpdateState(State s) { current.set(s); }

    public State get() { return current.get(); }
}
