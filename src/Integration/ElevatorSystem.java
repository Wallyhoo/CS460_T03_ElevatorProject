package Integration;

import T01DoorAssembly.DoorDash;
import T01DoorAssembly.DoorManager;
import T01DoorAssembly.DoorTwin;
import T04ElevatorMotion.src.api.ShaftSpec;
import T04ElevatorMotion.src.assembly.CabinAssembly;
import T04ElevatorMotion.src.assembly.CabinRunner;
import T04ElevatorMotion.src.bus.BusSource;
import T04ElevatorMotion.src.gui.CabinView;
import T04ElevatorMotion.src.gui.ElevatorViewController;
import T04ElevatorMotion.src.manager.SimulationManager;
import T04ElevatorMotion.src.sim.MotionEngine;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The elevator system: 4 cars (Team 4) and 4 doors (Team 1).
 *
 * Every car and every door opens its own connection to the given bus, so they talk to each
 * other, and to the control center, panels and Command Center, only through bus messages.
 *
 * TODO(cab-controller): each car's BusCabinGateway (Team 4) only moves the car. It does not yet
 *   open/close the doors (DOOR_COMMAND), chime, buzz, handle FIRE or ELEVATOR_COMMAND, publish
 *   SERVICE_STATUS, or publish CABIN_STATUS while moving. Those come from the new cab controller
 *   in T04ElevatorMotion/src/bus/BusCabinGateway.java. Nothing in this file has to change for it.
 */
public final class ElevatorSystem {

    public static final int CARS = 4;

    private final List<CabinRunner> runners = new ArrayList<>();
    private final List<DoorDash> doorLinks = new ArrayList<>();
    private final List<DoorManager> doorManagers = new ArrayList<>();
    private final List<DoorTwin> doors = new ArrayList<>();
    private final List<CabinView> views = new ArrayList<>();
    private final List<DoorView> doorViews = new ArrayList<>();
    private final List<SimulationManager> managers = new ArrayList<>();
    private BusSource bus;

    /** Starts the 4 cars and their doors on the bus at busHost:busPort. No window. */
    public void startCars(String busHost, int busPort) throws IOException {
        bus = new BusSource(busHost, busPort);
        ShaftSpec spec = new ShaftSpec(MotionEngine.FLOORS, MotionEngine.FLOOR_HEIGHT, MotionEngine.LEVER_MARGIN,
                MotionEngine.CRUISE_SPEED, MotionEngine.ACCELERATION, MotionEngine.DECELERATION);
        for (int n = 1; n <= CARS; n++) {
            // The door: its simulation, its rules, and its own bus connection.
            DoorTwin twin = new DoorTwin(n);
            // TODO(cab-controller): hold time 0 turns the door's own auto-close off, because the cab
            //   controller is meant to close the doors. Until the cab controller exists nothing sends
            //   DOOR_COMMAND, so the doors simply stay shut. If you need the doors to cycle on their
            //   own before then, use DoorManager.DEFAULT_HOLD_SEC here instead of 0.
            DoorManager doorManager = new DoorManager(twin, n, 0);
            doorManager.start();
            DoorDash doorLink = new DoorDash(doorManager, busHost, busPort);
            doorLink.start();
            doors.add(twin);
            doorManagers.add(doorManager);
            doorLinks.add(doorLink);
            doorViews.add(doorView(twin));

            // The car: motion, trip controller and bus gateway, with its own bus connection.
            CabinAssembly car = new CabinAssembly(n, bus.open());
            SimulationManager manager = new SimulationManager(car.trip(), car.engine()::tick);
            manager.setBeforeStep(car.gateway()::update);
            managers.add(manager);
            runners.add(new CabinRunner("elevator-" + n, manager, null));
            // TODO(door-in-cabinview): once T04's CabinView carries the door (5th field), pass doorView(twin)
            //   there too, so Team 4's own tower window can show the doors. The integrated window
            //   does not need it: it gets the doors from doors() below.
            views.add(new CabinView("Elevator " + n, car.engine(), car.trip()::getNudgingFloor, spec));
        }
        runners.forEach(CabinRunner::start);
    }

    /** What the GUIs draw: one read-only view per car, in car order. */
    public List<CabinView> views() {
        return views;
    }

    /** Each car's door, in car order (same order as views()). */
    public List<DoorView> doors() {
        return doorViews;
    }

    /** Simulation speed for all cars: 1 = real time. */
    public void setTimeScale(double scale) {
        managers.forEach(m -> m.setTimeScale(scale));
    }

    /** Opens Team 4's own tower window (single and world views, speed graph). Call on the JavaFX thread. */
    public void openTowerWindow(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/NakatomiTower.fxml"));
        Parent root = loader.load();
        ElevatorViewController controller = loader.getController();
        stage.setTitle("Elevator system — cars and doors");
        stage.setScene(new Scene(root));
        stage.show();
        controller.start();
        controller.setCabins(views);
        controller.setSpeedHandler(this::setTimeScale);
    }

    /** Stops the cars and doors and closes their bus connections. */
    public void stop() {
        runners.forEach(CabinRunner::stop);
        doorLinks.forEach(DoorDash::stop);
        doorManagers.forEach(DoorManager::stop);
        doors.forEach(DoorTwin::stop);
        if (bus != null) bus.close();
    }

    private static DoorView doorView(DoorTwin twin) {
        return new DoorView() {
            @Override
            public double position() {
                return twin.getPosition();
            }
            @Override
            public String state() {
                return twin.getState().name();
            }
            @Override
            public boolean closedSensor() {
                return twin.isClosedSensor();
            }
            @Override
            public boolean leftOpenSensor() {
                return twin.isOpenLeftSensor();
            }
            @Override
            public boolean rightOpenSensor() {
                return twin.isOpenRightSensor();
            }
            @Override
            public boolean beamBroken() {
                return twin.isBeamBroken();
            }
            @Override
            public boolean sillLoaded() {
                return twin.isSillLoaded();
            }
            @Override
            public boolean blocked() {
                return twin.hasObstruction();
            }
            @Override
            public void setBlocked(boolean blocked) {
                twin.placeObjectInDoorway(blocked);
            }
            @Override
            public void setSillLoaded(boolean loaded) {
                twin.placeObjectOnSill(loaded);
            }
            @Override
            public boolean overweight() {
                return false;
            }
            @Override
            public void setOverweight(boolean overweight) {
                // Not currently supported.
            }
            @Override
            public boolean overweightSupported() {
                return false;
            }
        };
    }
}
