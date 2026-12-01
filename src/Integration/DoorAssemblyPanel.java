package Integration;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

public class DoorAssemblyPanel extends VBox {

    private final DoorView door;

    private final Label state = new Label();
    private final ProgressBar position = new ProgressBar(0);

    private final Circle leftSensor = new Circle(6);
    private final Circle rightSensor = new Circle(6);
    private final Circle closedSensor = new Circle(6);

    private final Circle beamSensor = new Circle(6);
    private final Circle sillSensor = new Circle(6);

    private final ToggleButton blockBeam =
            new ToggleButton("Block beam");

    private final ToggleButton loadSill =
            new ToggleButton("Load sill");

    public DoorAssemblyPanel(DoorView door) {
        this.door = door;

        setSpacing(5);
        setPadding(new Insets(8));
        setPrefWidth(270);

        setStyle(
                "-fx-background-color: #f5f5f5;" +
                        "-fx-border-color: #9a9a9a;"
        );

        Label title = new Label("Door Assembly");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        state.setStyle("-fx-font-size: 15px;");
        blockBeam.setStyle("-fx-font-size: 14px;");
        loadSill.setStyle("-fx-font-size: 14px;");

        position.setMaxWidth(Double.MAX_VALUE);

        HBox positionSensors = new HBox(
                12,
                indicator("Left open", leftSensor),
                indicator("Closed", closedSensor),
                indicator("Right open", rightSensor)
        );

        positionSensors.setAlignment(Pos.CENTER);

        HBox obstructionSensors = new HBox(
                20,
                indicator("Beam", beamSensor),
                indicator("Sill", sillSensor)
        );

        obstructionSensors.setAlignment(Pos.CENTER);

        blockBeam.setOnAction(e ->
                door.setBlocked(blockBeam.isSelected())
        );

        loadSill.setOnAction(e ->
                door.setSillLoaded(loadSill.isSelected())
        );

        HBox controls = new HBox(8, blockBeam, loadSill);
        controls.setAlignment(Pos.CENTER);

        getChildren().addAll(
                title,
                state,
                position,
                positionSensors,
                obstructionSensors,
                controls
        );

        update();
    }

    private VBox indicator(String name, Circle light) {
        Label label = new Label(name);
        label.setStyle("-fx-font-size: 13px;");

        VBox box = new VBox(3, light, label);
        box.setAlignment(Pos.CENTER);

        return box;
    }

    public void update() {

        state.setText("Door: " + door.state());

        position.setProgress(door.position());

        // Position sensors illuminate when triggered.
        leftSensor.setFill(
                door.leftOpenSensor() ? Color.GREEN : Color.GRAY
        );

        rightSensor.setFill(
                door.rightOpenSensor() ? Color.GREEN : Color.GRAY
        );

        closedSensor.setFill(
                door.closedSensor() ? Color.GREEN : Color.GRAY
        );

        // Obstruction sensors turn red when triggered.
        beamSensor.setFill(
                door.beamBroken() ? Color.RED : Color.GREEN
        );

        sillSensor.setFill(
                door.sillLoaded() ? Color.RED : Color.GREEN
        );

        blockBeam.setSelected(door.beamBroken());
        loadSill.setSelected(door.sillLoaded());
    }
}
