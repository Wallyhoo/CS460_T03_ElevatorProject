package T03ControlCenter;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class OutgoingMessages {
    private final ConcurrentLinkedQueue<ReturnMessages> queue = new ConcurrentLinkedQueue<>();

    public void send(ReturnMessages m) { queue.offer(m); }   // decision thread
    public ReturnMessages poll() { return queue.poll(); }
}
