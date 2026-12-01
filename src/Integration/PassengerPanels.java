package Integration;

import T02ButtonPanels.java.Panel.Direction;
import T02ButtonPanels.java.Panel.ElevatorPanel.ElevatorPanel;
import T02ButtonPanels.java.Panel.FloorPanel.FloorPanel;
import T04ElevatorMotion.src.bus.SocketBusDispatcher;
import Utilities.Message;
import Utilities.Topics;
import javafx.application.Platform;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Team 2's passenger-facing panels on the bus: the 4 car panels (inside each cab) and the
 * 10 hallway panels, all over one bus connection.
 *
 * Publishes: CABIN_CALL and KEY (car panels), UP_CALL, DOWN_CALL and FIRE = 1 (hall panels).
 * Reads: CABIN_STATUS (floor and direction displays), CLEAR_BUTTONS, CLEAR_REQUEST,
 * BUZZER, ARRIVAL_CHIME and FIRE. Every change to a panel happens on the JavaFX thread.
 *
 * The panels report presses through handlers: a new floor button press, a key turn, an Up/Down
 * call (each direction kept separately) and an alarm press (which can only raise the alarm;
 * only FIRE = 0 clears it). Passengers cannot start or stop the buzzer, and each car's buzzer
 * is independent even though the panels share one sound.
 */
public final class PassengerPanels {

    public static final int CARS = 4;
    public static final int FLOORS = 10;
    private static final int[] TOPICS = {Topics.CABIN_STATUS, Topics.CLEAR_BUTTONS, Topics.CLEAR_REQUEST,
            Topics.BUZZER, Topics.ARRIVAL_CHIME, Topics.FIRE};

    private final ElevatorPanel[] carPanels = new ElevatorPanel[CARS + 1];   // index 1..4
    private final FloorPanel[] floorPanels = new FloorPanel[FLOORS + 1];     // index 1..10
    private boolean applyingBusFire = false;    // true while FIRE from the bus updates the alarm lights
    private SocketBusDispatcher bus;
    private ScheduledExecutorService poller;

    /** Builds the panels. Call on the JavaFX thread. */
    public PassengerPanels() {
        for (int e = 1; e <= CARS; e++) {
            final int car = e;
            ElevatorPanel panel = new ElevatorPanel(car);
            panel.updateFloorDisplay(1);
            panel.updateDirDisplay(Direction.IDLE);
            panel.setFloorRequestHandler(floor -> publish(Message.cabinCall(car, floor)));
            panel.setKeyHandler(inserted -> publish(Message.key(car, inserted)));
            carPanels[car] = panel;
        }
        for (int f = 1; f <= FLOORS; f++) {
            final int floor = f;
            FloorPanel panel = new FloorPanel(String.valueOf(floor));
            panel.setDirectionRequestHandler(direction -> {
                if (direction == Direction.UP) publish(Message.upCall(floor));
                if (direction == Direction.DOWN) publish(Message.downCall(floor));
            });
            panel.setAlarmHandler((name, on) -> {
                if (applyingBusFire || !on) return;
                publish(Message.fire(true));
                // The bus never echoes our own message, so light every hall panel's alarm here.
                applyingBusFire = true;
                for (int g = 1; g <= FLOORS; g++) floorPanels[g].setAlarmOn(true);
                applyingBusFire = false;
            });
            floorPanels[floor] = panel;
        }
    }

    public ElevatorPanel carPanel(int car) { return carPanels[car]; }

    public FloorPanel floorPanel(int floor) { return floorPanels[floor]; }

    /** Connects to the bus at host:port and starts following it. */
    public void connect(String host, int port) throws IOException {
        bus = SocketBusDispatcher.connect(host, port, 50);
        bus.register();
        for (int topic : TOPICS) bus.subscribe(topic, Topics.ALL);
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "panels-bus");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleWithFixedDelay(this::poll, 0, 20, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (poller != null) poller.shutdownNow();
        if (bus != null) bus.close();
    }

    private void publish(Message m) {
        if (bus != null) bus.publish(m);
    }

    private void poll() {
        try {
            for (int topic : TOPICS) {
                Optional<Message> m;
                while ((m = bus.get(topic, Topics.ALL)).isPresent()) {
                    Message msg = m.get();
                    Platform.runLater(() -> apply(msg));
                }
            }
        } catch (RuntimeException e) {
            System.err.println("Passenger panels: " + e);
        }
    }

    /** Applies one bus message to the panels (JavaFX thread). */
    private void apply(Message m) {
        int car = m.subtopic();
        boolean validCar = car >= 1 && car <= CARS;
        switch (m.topic()) {
            case Topics.CABIN_STATUS -> {
                int floor = m.payload(2);
                if (!validCar || floor < 1 || floor > FLOORS) return;
                Direction dir = switch (m.payload(3)) {
                    case Message.DIR_UP -> Direction.UP;
                    case Message.DIR_DOWN -> Direction.DOWN;
                    default -> Direction.IDLE;
                };
                carPanels[car].updateFloorDisplay(floor);
                carPanels[car].updateDirDisplay(dir);
                for (int f = 1; f <= FLOORS; f++) floorPanels[f].updateElevatorStatus(car, floor, dir);
            }
            case Topics.CLEAR_BUTTONS -> {
                int floor = m.payload(1);
                if (validCar && floor >= 1 && floor <= FLOORS) carPanels[car].resetBtn(floor);
            }
            case Topics.CLEAR_REQUEST -> {
                int floor = m.payload(1), button = m.payload(2);
                if (floor < 1 || floor > FLOORS) return;
                if (button == Message.DIR_UP || button == Message.DIR_BOTH) floorPanels[floor].setUpRequested(false);
                if (button == Message.DIR_DOWN || button == Message.DIR_BOTH) floorPanels[floor].setDownRequested(false);
            }
            case Topics.BUZZER -> {
                if (!validCar) return;
                if (m.flag(1)) carPanels[car].playBuzz();
                else carPanels[car].stopBuzz();
            }
            case Topics.ARRIVAL_CHIME -> {
                if (validCar) carPanels[car].ding();
            }
            case Topics.FIRE -> {
                applyingBusFire = true;   // so the panels' alarm handler does not publish it back
                for (int f = 1; f <= FLOORS; f++) floorPanels[f].setAlarmOn(m.flag(1));
                applyingBusFire = false;
            }
            default -> { }
        }
    }
}