package Integration;

import T02ButtonPanels.java.Panel.Direction;
import T02ButtonPanels.java.Panel.ElevatorPanel.ElevatorPanel;
import T02ButtonPanels.java.Panel.FloorPanel.FloorPanel;
import T04ElevatorMotion.src.bus.SocketBusDispatcher;
import Utilities.Message;
import Utilities.Topics;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Team 2's passenger-facing panels on the bus: the 4 car panels (inside each cab) and the
 * 10 hallway panels, all over one bus connection.
 *
 * Publishes: CABIN_CALL (car panels), UP_CALL, DOWN_CALL and FIRE = 1 (hall panels).
 * Reads: CABIN_STATUS (floor and direction displays), CLEAR_BUTTONS, CLEAR_REQUEST,
 * BUZZER, ARRIVAL_CHIME and FIRE. Every change to a panel happens on the JavaFX thread.
 *
 * This version works with Team 2's panels exactly as they are. Where they lack something, it
 * uses a workaround or leaves a TODO:
 *   TODO(t2-floor-hook): ElevatorPanel has no callback for a pressed floor button, so this class
 *     checks btnPressed(floor) ten times a second and publishes CABIN_CALL when a button lights.
 *     Replace with ElevatorPanel.setFloorRequestHandler(...) once Team 2's panel has it.
 *   TODO(t2-key-hook): the key cannot be read or hooked, so KEY is never published.
 *     Needs ElevatorPanel.setKeyHandler(...).
 *   TODO(t2-two-calls): FloorPanel keeps one requested direction, so Down replaces Up on screen
 *     (both calls are still published). Needs separate Up/Down flags in FloorPanel and FloorPanelGUI.
 *   TODO(t2-alarm-raise-only): a second ALARM press turns the hall alarm light off locally (it is
 *     not published). Needs FloorPanel to ignore the second press; only FIRE = 0 should clear it.
 *   TODO(t2-buzzer): passengers can click the buzzer image to start and stop it, and the 4 panels
 *     share one buzzer sound, so one car stopping its buzzer silences another's.
 */
public final class PassengerPanels {

    public static final int CARS = 4;
    public static final int FLOORS = 10;
    private static final int[] TOPICS = {Topics.CABIN_STATUS, Topics.CLEAR_BUTTONS, Topics.CLEAR_REQUEST,
            Topics.BUZZER, Topics.ARRIVAL_CHIME, Topics.FIRE};

    private final ElevatorPanel[] carPanels = new ElevatorPanel[CARS + 1];   // index 1..4
    private final FloorPanel[] floorPanels = new FloorPanel[FLOORS + 1];     // index 1..10
    private final boolean[][] buttonWasLit = new boolean[CARS + 1][FLOORS + 1];
    private boolean applyingBusFire = false;    // true while FIRE from the bus updates the alarm lights
    private SocketBusDispatcher bus;
    private ScheduledExecutorService poller;

    /** Builds the panels. Call on the JavaFX thread. */
    public PassengerPanels() {
        for (int e = 1; e <= CARS; e++) {
            ElevatorPanel panel = new ElevatorPanel(e);
            panel.updateFloorDisplay(1);
            panel.updateDirDisplay(Direction.IDLE);
            carPanels[e] = panel;
        }
        for (int f = 1; f <= FLOORS; f++) {
            final int floor = f;
            FloorPanel panel = new FloorPanel(String.valueOf(floor));
            panel.setDirectionRequestHandler(direction -> {
                if (direction == Direction.UP) publish(Message.upCall(floor));
                if (direction == Direction.DOWN) publish(Message.downCall(floor));
            });
            panel.setAlarmHandler((name, on) -> {
                if (applyingBusFire || !on) return;   // TODO(t2-alarm-raise-only): a second press turns it off locally
                publish(Message.fire(true));
                // The bus never echoes our own message, so light every hall panel's alarm here.
                applyingBusFire = true;
                for (int g = 1; g <= FLOORS; g++) floorPanels[g].setAlarmOn(true);
                applyingBusFire = false;
            });
            floorPanels[floor] = panel;
        }

        // TODO(t2-floor-hook): watch the floor buttons, because ElevatorPanel cannot tell us about a press.
        Timeline watchButtons = new Timeline(new KeyFrame(Duration.millis(100), e -> publishNewButtonPresses()));
        watchButtons.setCycleCount(Timeline.INDEFINITE);
        watchButtons.play();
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

    /** Publishes CABIN_CALL for every floor button that has lit since the last look (JavaFX thread). */
    private void publishNewButtonPresses() {
        for (int e = 1; e <= CARS; e++) {
            for (int f = 1; f <= FLOORS; f++) {
                boolean lit = carPanels[e].btnPressed(f);
                if (lit && !buttonWasLit[e][f]) publish(Message.cabinCall(e, f));
                buttonWasLit[e][f] = lit;
            }
        }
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
                // TODO(t2-two-calls): with separate Up/Down flags, clear only the direction in P2.
                Direction lit = floorPanels[floor].getRequestedDirection();
                boolean clearsIt = button == Message.DIR_BOTH
                        || (button == Message.DIR_UP && lit == Direction.UP)
                        || (button == Message.DIR_DOWN && lit == Direction.DOWN);
                if (clearsIt) floorPanels[floor].updateDirection(Direction.IDLE);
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
