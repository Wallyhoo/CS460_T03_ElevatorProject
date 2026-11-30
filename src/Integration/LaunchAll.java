package Integration;

import T05CommandCenter.command.BusConnection;
import T05CommandCenter.command.CommandCenterView;
import T05CommandCenter.command.SoftwareBusManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.Socket;
import java.util.List;

/**
 * Starts the whole elevator demo on one machine, in one program, in this order:
 *
 *   1. Team 3's Virtual Router                        port 5555
 *   2. one Software Bus per subsystem, each linked to the router:
 *        Command Center 6000, elevator system 6001, passenger panels 6002, control center 6004
 *   3. the control center (T03ControlCenter) on its bus
 *   4. the elevator system: 4 cars (Team 4) and 4 doors (Team 1)
 *   5. the passenger panels (Team 2) on their bus
 *   6. the Command Center (Team 5) on its bus
 *   7. the integrated window
 *
 * Subsystems talk to each other only through bus messages; the window only places their views.
 * Options: --tower also opens Team 4's own tower window (speed graph, world view).
 *
 * TODO(control-center-router): step 3 passes the router arguments "localhost 5555 6004". The control
 *   center's Main must start its bus through BusConnection (the fixed T03ControlCenter/Main.java) for
 *   this to work; the current Main treats 3 arguments as "start my own bus on 1133", which is not
 *   linked to the router, so no other subsystem would hear it. Its other fixes (elevator numbers
 *   1-4, direction codes, CLEAR_REQUEST codes, the dirty flag) are needed before it can command cars.
 * TODO(service-status): the Command Center confirms "out of service" from SERVICE_STATUS (topic 20),
 *   which needs Utilities/Topics + Message, the cab controller, and Team 5's SoftwareBusManager changes.
 */
public class LaunchAll extends Application {

    public static final String HOST = "localhost";
    public static final int ROUTER_PORT = 5555;
    public static final int COMMAND_CENTER_BUS = 6000;
    public static final int ELEVATOR_BUS = 6001;
    public static final int PANELS_BUS = 6002;
    public static final int CONTROL_CENTER_BUS = 6004;

    private ElevatorSystem elevators;
    private PassengerPanels panels;
    private SoftwareBusManager commandCenterLink;

    @Override
    public void start(Stage stage) throws Exception {
        // 1. Router
        daemon("virtual-router", () -> VirtualRouter.VRMain.main(new String[] {Integer.toString(ROUTER_PORT)}));
        waitForPort(ROUTER_PORT);

        // 2. One bus per subsystem, each linked to the router
        String router = Integer.toString(ROUTER_PORT);
        BusConnection ccBus = BusConnection.open(COMMAND_CENTER_BUS, new String[] {HOST, router, Integer.toString(COMMAND_CENTER_BUS)});
        BusConnection elevatorBus = BusConnection.open(ELEVATOR_BUS, new String[] {HOST, router, Integer.toString(ELEVATOR_BUS)});
        BusConnection panelsBus = BusConnection.open(PANELS_BUS, new String[] {HOST, router, Integer.toString(PANELS_BUS)});
        waitForPort(COMMAND_CENTER_BUS);
        waitForPort(ELEVATOR_BUS);
        waitForPort(PANELS_BUS);

        // 3. Control center: starts its own bus on 6004, linked to the router
        daemon("control-center", () -> T03ControlCenter.Main.main(new String[] {HOST, router, Integer.toString(CONTROL_CENTER_BUS)}));
        try {
            waitForPort(CONTROL_CENTER_BUS);
        } catch (IOException e) {
            // TODO(control-center-router): expected until T03ControlCenter/Main.java starts its bus through BusConnection.
            System.err.println("[TODO] control center bus " + CONTROL_CENTER_BUS + " is not up: the control center is not on the router, "
                    + "so calls will not be dispatched. Continuing without it.");
        }

        // 4. Cars and doors
        elevators = new ElevatorSystem();
        elevators.startCars(elevatorBus.host, elevatorBus.port);

        // 5. Passenger panels
        panels = new PassengerPanels();
        panels.connect(panelsBus.host, panelsBus.port);

        // 6. Command Center
        CommandCenterView commandCenter = new CommandCenterView();
        commandCenterLink = new SoftwareBusManager(ccBus.host, ccBus.port);
        commandCenterLink.start(commandCenter);

        // 7. The window
        new IntegratedDisplay(elevators, panels, commandCenter.getRoot()).show(stage);
        stage.setOnCloseRequest(e -> Platform.exit());
        if (getParameters().getRaw().contains("--tower")) {
            elevators.openTowerWindow(new Stage());
        }
        System.out.println("Elevator demo running: router " + ROUTER_PORT + ", buses " + COMMAND_CENTER_BUS + ", "
                + ELEVATOR_BUS + ", " + PANELS_BUS + ", " + CONTROL_CENTER_BUS);
    }

    @Override
    public void stop() {
        if (commandCenterLink != null) commandCenterLink.stop();
        if (panels != null) panels.stop();
        if (elevators != null) elevators.stop();
    }

    public static void main(String[] args) {
        launch(args);
        System.exit(0);   // the buses and the router have no stop method; end them with the program
    }

    // ---- helpers ---------------------------------------------------------------------

    private interface Body { void run() throws Exception; }

    private static void daemon(String name, Body body) {
        Thread t = new Thread(() -> {
            try {
                body.run();
            } catch (Exception e) {
                System.err.println(name + " stopped: " + e);
            }
        }, name);
        t.setDaemon(true);
        t.start();
    }

    /**
     * Waits up to 5 s for something to listen on the port, so the next step can connect.
     * TODO(bus-disconnect-trace): each probe connects and closes, and the current SoftwareBusClient prints a
     *   NullPointerException stack trace when a client closes. Harmless; it goes away with the
     *   SoftwareBusClient fix (leave the read loop quietly when readMessage returns null).
     */
    private static void waitForPort(int port) throws IOException, InterruptedException {
        for (int i = 0; i < 50; i++) {
            try (Socket s = new Socket(HOST, port)) {
                return;
            } catch (IOException e) {
                Thread.sleep(100);
            }
        }
        throw new IOException("nothing is listening on port " + port + " (is another copy of the demo running?)");
    }
}
