package Integration;

import T02ButtonPanels.java.Panel.FloorPanel.FloorPanel;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import T04ElevatorMotion.src.api.CabinSnapshot;
import T04ElevatorMotion.src.api.Direction;
import T04ElevatorMotion.src.gui.CabinView;
import T04ElevatorMotion.src.gui.ShaftView;
import T04ElevatorMotion.src.sim.MotionEngine;
import javafx.animation.AnimationTimer;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The one demo window. It only places each team's own JavaFX widgets; every widget still
 * gets its data the way it always did (the shafts from Team 4's cars, the panels and the
 * Command Center from the bus).
 *
 * The whole layout is scaled to fit the window, so it works on any screen size.
 *
 * TODO(shaftview-doors): Team 4's ShaftView does not move the door leaves drawn in Shaft.fxml, so
 *   this window finds them by their fx:id ("doorLeft", "doorRight", "doorOpening") and moves them
 *   itself (see updateDoor). If ShaftView gets its own door animation, delete updateDoor.
 */
public final class IntegratedDisplay {

    private static final double COLUMN_WIDTH = 270;
    private static final double SHAFT_VIEW_HEIGHT = 420;
    private static final double SHAFT_SCALE = 0.62;      // Team 4 draws 20 px per foot; this shows about 2 floors
    private static final double CAR_PANEL_SCALE = 1.0;
    private static final String CARD_STYLE = "-fx-background-color: #e2e2e2; -fx-background-radius: 6;";
    private static final String PICK_STYLE = "-fx-font-size: 16px;";
    private static final double CELL_INSET = 12;   // space between a bottom-row panel and its column's edges
    private static final double HALL_TOP = 36;     // the hall panel starts below the picker's "Hallway" title

    private final ElevatorSystem elevators;
    private final PassengerPanels panels;
    private final Parent commandCenter;

    private final List<ShaftView> shafts = new ArrayList<>();
    private final List<DoorLeaves> doorLeaves = new ArrayList<>();
    private final List<DoorAssemblyPanel> doorPanels = new ArrayList<>();
    private final List<Label> carHeaders = new ArrayList<>();
    private final List<Region> carPanelHolders = new ArrayList<>();
    // private final List<ToggleButton[]> doorSwitches = new ArrayList<>();
    private final Label[] floorCalls = new Label[PassengerPanels.FLOORS + 1];
    private final StackPane hallPanelHolder = new StackPane();
    private final Button[] floorButtons = new Button[PassengerPanels.FLOORS + 1];
    private final Node[] hallPanels = new Node[PassengerPanels.FLOORS + 1];   // each floor's panel, wrapped once
    private final Scale hallScale = new Scale(1, 1, 0, 0);
    private int shownFloor = 1;

    public IntegratedDisplay(ElevatorSystem elevators, PassengerPanels panels, Parent commandCenter) {
        this.elevators = elevators;
        this.panels = panels;
        this.commandCenter = commandCenter;
    }

    /** Builds the window on the given stage and starts redrawing it. Call on the JavaFX thread. */
    public void show(Stage stage) throws IOException {
        HBox cars = new HBox(10);
        List<CabinView> views = elevators.views();
        for (int i = 0; i < views.size(); i++) {
            cars.getChildren().add(carColumn(i + 1, views.get(i), elevators.doors().get(i)));
        }

        // Top row: the four elevators. Bottom row, lined up with them as if in a grid:
        //   the floor picker under Elevator 1's shaft, the chosen floor's hall panel starting in line
        //   with Elevator 1's car panel and running to the end of Elevator 2, and the Command Center
        //   under Elevators 3-4.
        Region firstCarPanel = carPanelHolders.get(0);
        double gap = cars.getSpacing();
        // The hall panel's left edge = the car panel's left edge, so its cell starts CELL_INSET before that.
        DoubleBinding pickerWidth = Bindings.createDoubleBinding(
                () -> firstCarPanel.getLayoutX() - gap - CELL_INSET, firstCarPanel.layoutXProperty());
        VBox pickerCell = new VBox(floorPicker());
        pickerCell.setPadding(new Insets(0, 0, 0, 8));
        fixWidth(pickerCell, pickerWidth);

        DoubleBinding hallSpan = spanWidth(cars, 0, 1).subtract(pickerWidth).subtract(gap);
        VBox hallCell = new VBox(hallPanelHolder);
        fixWidth(hallCell, hallSpan);
        hallPanelHolder.setAlignment(Pos.TOP_LEFT);
        hallPanelHolder.setPadding(new Insets(HALL_TOP, CELL_INSET, 0, CELL_INSET));   // line up under the picker's title

        // The Command Center is scaled so it fills exactly the width of Elevators 3-4.
        DoubleBinding ccSpan = spanWidth(cars, 2, 3);
        Scale ccScale = new Scale(1, 1, 0, 0);
        DoubleBinding ccFactor = Bindings.createDoubleBinding(() -> {
            double natural = commandCenter.prefWidth(-1);
            return natural > 0 ? ccSpan.get() / natural : 1;
        }, ccSpan);
        ccScale.xProperty().bind(ccFactor);
        ccScale.yProperty().bind(ccFactor);
        commandCenter.getTransforms().add(ccScale);
        VBox ccCell = new VBox(new Group(commandCenter));
        fixWidth(ccCell, ccSpan);

        // The hall panel fills its cell's width, but is never taller than the Command Center beside it.
        Node samplePanel = panels.floorPanel(1).getGui();
        DoubleBinding hallFactor = Bindings.createDoubleBinding(() -> {
            double w = samplePanel.getLayoutBounds().getWidth(), h = samplePanel.getLayoutBounds().getHeight();
            double ccHeight = commandCenter.getLayoutBounds().getHeight() * ccFactor.get();
            if (w <= 0 || h <= 0 || ccHeight <= 0) return 1.0;
            double byWidth = (hallSpan.get() - 2 * CELL_INSET) / w;
            double byHeight = (ccHeight - HALL_TOP) / h;
            return Math.max(0.1, Math.min(byWidth, byHeight));
        }, hallSpan, ccFactor, samplePanel.layoutBoundsProperty(), commandCenter.layoutBoundsProperty());
        hallScale.xProperty().bind(hallFactor);
        hallScale.yProperty().bind(hallFactor);

        for (Region cell : List.of(pickerCell, hallCell, ccCell)) {
            cell.setStyle(CARD_STYLE);
            cell.setPadding(new Insets(6, cell.getPadding().getRight(), 10, cell.getPadding().getLeft()));
        }
        HBox bottom = new HBox(cars.getSpacing(), pickerCell, hallCell, ccCell);
        bottom.setAlignment(Pos.TOP_LEFT);

        BorderPane content = new BorderPane();
        content.setTop(header());
        content.setCenter(cars);
        content.setBottom(bottom);
        BorderPane.setMargin(cars, new Insets(8, 0, 12, 0));
        content.setPadding(new Insets(12));
        content.setStyle("-fx-background-color: #ececec;");

        // Scale the whole layout to fit the window, keeping its proportions.
        Group fitted = new Group(content);
        StackPane root = new StackPane(fitted);
        root.setStyle("-fx-background-color: #ececec;");
        Scale fit = new Scale(1, 1, 0, 0);
        content.getTransforms().add(fit);
        Runnable refit = () -> {
            double w = content.getLayoutBounds().getWidth(), h = content.getLayoutBounds().getHeight();
            if (w <= 0 || h <= 0) return;
            double s = Math.min(root.getWidth() / w, root.getHeight() / h);
            fit.setX(s);
            fit.setY(s);
        };
        root.widthProperty().addListener((o, a, b) -> refit.run());
        root.heightProperty().addListener((o, a, b) -> refit.run());
        content.layoutBoundsProperty().addListener((o, a, b) -> refit.run());

        var screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1700, screen.getWidth()), Math.min(1050, screen.getHeight()));
        stage.setTitle("Elevator system — integrated demo");
        stage.setScene(scene);
        stage.show();
        showFloor(1);

        new AnimationTimer() {
            @Override public void handle(long now) { redraw(now); }
        }.start();
    }

    // ---- parts of the window ---------------------------------------------------------

    private Node header() {
        Label title = new Label("Elevator system — Teams 1–5 on the Software Bus");
        title.setStyle("-fx-font-size: 26px; -fx-font-weight: bold;");
        Label speedLabel = new Label("Simulation speed: 1.0x");
        speedLabel.setStyle("-fx-font-size: 16px;");
        Slider speed = new Slider(0.5, 8, 1);
        speed.setMajorTickUnit(0.5);
        speed.setMinorTickCount(0);
        speed.setSnapToTicks(true);
        speed.setPrefWidth(260);
        speed.valueProperty().addListener((o, a, v) -> {
            elevators.setTimeScale(v.doubleValue());
            speedLabel.setText(String.format("Simulation speed: %.1fx", v.doubleValue()));
        });
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox bar = new HBox(12, title, gap, speedLabel, speed);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

        /** One car: header, Team 4's shaft following the cab and Team 1's door panel, with Team 2's car panel to the right. */  private Node carColumn(int car, CabinView view, DoorView door) throws IOException {
        Label header = new Label("Elevator " + car);
        header.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        carHeaders.add(header);

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/Shaft.fxml"));
        loader.load();
        ShaftView shaft = loader.getController();
        shaft.show(view);
        shafts.add(shaft);
        doorLeaves.add(DoorLeaves.find(shaft.getRoot()));

        // The scale sits on the holder, so ShaftView.centerOn() keeps working in Team 4's own (unscaled) units.
        Group holder = new Group(shaft.getRoot());
        holder.getTransforms().add(new Scale(SHAFT_SCALE, SHAFT_SCALE, 0, 0));
        holder.setLayoutX((COLUMN_WIDTH - 300 * SHAFT_SCALE) / 2);
        Pane port = new Pane(holder);
        port.setPrefSize(COLUMN_WIDTH, SHAFT_VIEW_HEIGHT);
        port.setMinSize(COLUMN_WIDTH, SHAFT_VIEW_HEIGHT);
        port.setMaxSize(COLUMN_WIDTH, SHAFT_VIEW_HEIGHT);
        port.setClip(new Rectangle(COLUMN_WIDTH, SHAFT_VIEW_HEIGHT));
        port.setStyle("-fx-background-color: white; -fx-border-color: #9a9a9a;");

        DoorAssemblyPanel doorPanel = new DoorAssemblyPanel(door);
        doorPanels.add(doorPanel);

        // Shaft and door on the left, Team 2's car panel beside them on the right.
        VBox shaftAndDoor = new VBox(6, header, port, doorPanel);
        shaftAndDoor.setAlignment(Pos.TOP_CENTER);
        shaftAndDoor.setPrefWidth(COLUMN_WIDTH);
        shaftAndDoor.setMinWidth(COLUMN_WIDTH);
        Node carPanel = scaled(panels.carPanel(car).getGui(), CAR_PANEL_SCALE);
        VBox panelHolder = new VBox(carPanel);
        carPanelHolders.add(panelHolder);
        panelHolder.setPadding(new Insets(28, 0, 0, 0));   // line the panel up with the top of the shaft
        HBox unit = new HBox(8, shaftAndDoor, panelHolder);
        unit.setAlignment(Pos.TOP_LEFT);
        unit.setPadding(new Insets(6));
        unit.setStyle(CARD_STYLE);
        return unit;
    }

  /** Under Elevator 1: one row per floor (top floor first) showing its lit calls; pick one to use its panel. */
    private Node floorPicker() {
        Label title = new Label("Hallway");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        GridPane floors = new GridPane();
        floors.setHgap(10);
        floors.setVgap(4);
        for (int f = PassengerPanels.FLOORS; f >= 1; f--) {
            final int floor = f;
            Button pick = new Button("Floor " + f);
            pick.setPrefSize(120, 34);
            pick.setStyle(PICK_STYLE);
            pick.setOnAction(e -> showFloor(floor));
            Label calls = new Label();
            calls.setMinWidth(70);
            floorButtons[f] = pick;
            floorCalls[f] = calls;
            floors.addRow(PassengerPanels.FLOORS - f, pick, calls);
        }
        Label hint = new Label("Pick a floor to use\nits hall panel →");
        hint.setStyle("-fx-font-size: 15px;");
        VBox picker = new VBox(8, title, floors, hint);
        picker.setAlignment(Pos.TOP_LEFT);
        return picker;
    }

    private void showFloor(int floor) {
        shownFloor = floor;
        if (hallPanels[floor] == null) {
            Node gui = panels.floorPanel(floor).getGui();
            gui.getTransforms().add(hallScale);   // all floors share one scale, sized to the hall panel's cell
            hallPanels[floor] = new Group(gui);
        }
        hallPanelHolder.getChildren().setAll(hallPanels[floor]);
        for (int f = 1; f <= PassengerPanels.FLOORS; f++) {
            floorButtons[f].setStyle(f == floor ? PICK_STYLE + " -fx-font-weight: bold; -fx-base: #b9d7ff;" : PICK_STYLE);}
    }

    // ---- every frame -----------------------------------------------------------------

    private void redraw(long now) {
        List<CabinView> views = elevators.views();
        for (int i = 0; i < shafts.size(); i++) {
            CabinSnapshot s = views.get(i).cabin().snapshot();
            shafts.get(i).render(s, now);
            shafts.get(i).centerOn(SHAFT_VIEW_HEIGHT / SHAFT_SCALE);

            int floor = (int) Math.round(s.position() / MotionEngine.FLOOR_HEIGHT) + 1;
            floor = Math.max(1, Math.min(MotionEngine.FLOORS, floor));
            String arrow = s.state() == T04ElevatorMotion.src.api.MotionState.STOPPED ? ""
                    : s.direction() == Direction.Up ? "  ▲" : "  ▼";
            String fault = s.topLimitTripped() || s.bottomLimitTripped() ? "  EMERGENCY STOP" : "";
            carHeaders.get(i).setText("Elevator " + (i + 1) + "  ·  floor " + floor + arrow + fault);

            DoorView door = elevators.doors().get(i);
            doorLeaves.get(i).update(door);
            doorPanels.get(i).update();
        }
        for (int f = 1; f <= PassengerPanels.FLOORS; f++) {
            FloorPanel p = panels.floorPanel(f);
            // TODO(t2-two-calls): show Up and Down together once FloorPanel keeps both (isUpRequested/isDownRequested).
            var lit = p.getRequestedDirection();
            String text = (lit == T02ButtonPanels.java.Panel.Direction.UP ? "▲ " : lit == T02ButtonPanels.java.Panel.Direction.DOWN ? "▼ " : "")
                    + (p.alarmPressed() ? "ALARM" : "");
            floorCalls[f].setText(text);
            floorCalls[f].setStyle(p.alarmPressed() ? "-fx-font-size: 16px; -fx-text-fill: #c62828; -fx-font-weight: bold;"
                    : "-fx-font-size: 16px; -fx-text-fill: #2e7d32; -fx-font-weight: bold;");
        }
    }

    /**
     * The door leaves Team 4 drew on the cab in Shaft.fxml. They are moved here from the car's door.
     * TODO(shaftview-doors): delete once ShaftView animates its own doors.
     */
    private record DoorLeaves(javafx.scene.shape.Rectangle left, javafx.scene.shape.Rectangle right,
                              javafx.scene.shape.Rectangle opening, double leafWidth, double rightClosedX) {

        static DoorLeaves find(Node shaftRoot) {
            var left = (javafx.scene.shape.Rectangle) shaftRoot.lookup("#doorLeft");
            var right = (javafx.scene.shape.Rectangle) shaftRoot.lookup("#doorRight");
            var opening = (javafx.scene.shape.Rectangle) shaftRoot.lookup("#doorOpening");
            return new DoorLeaves(left, right, opening, left.getWidth(), right.getLayoutX());
        }

        void update(DoorView door) {
            double open = Math.max(0, Math.min(1, door.position()));
            double width = Math.max(0.5, leafWidth * (1 - open));
            left.setWidth(width);
            right.setWidth(width);
            right.setLayoutX(rightClosedX + leafWidth * open);
            opening.setFill(door.overweight() ? javafx.scene.paint.Color.web("#d1342a")
                    : door.blocked() ? javafx.scene.paint.Color.ORANGE : javafx.scene.paint.Color.web("#7c838a"));
        }
    }

    /** The width of top-row cells from..to (inclusive), including the gaps between them. */
    private static DoubleBinding spanWidth(HBox row, int from, int to) {
        Region[] cells = new Region[to - from + 1];
        for (int i = from; i <= to; i++) cells[i - from] = (Region) row.getChildren().get(i);
        javafx.beans.Observable[] deps = new javafx.beans.Observable[cells.length];
        for (int i = 0; i < cells.length; i++) deps[i] = cells[i].widthProperty();
        return Bindings.createDoubleBinding(() -> {
            double w = row.getSpacing() * (cells.length - 1);
            for (Region c : cells) w += c.getWidth();
            return w;
        }, deps);
    }

    /** Makes a bottom-row cell exactly as wide as the given span of the top row. */
    private static void fixWidth(Region cell, DoubleBinding width) {
        cell.minWidthProperty().bind(width);
        cell.prefWidthProperty().bind(width);
        cell.maxWidthProperty().bind(width);
    }

    /** Wraps a widget so layouts see it at the given scale. */
    private static Node scaled(Node node, double scale) {
        node.getTransforms().add(new Scale(scale, scale, 0, 0));
        return new Group(node);
    }
}
