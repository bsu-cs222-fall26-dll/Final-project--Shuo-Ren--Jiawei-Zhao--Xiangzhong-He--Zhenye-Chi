package edu.bsu.coursecompass;

import edu.bsu.coursecompass.application.PlannerController;
import edu.bsu.coursecompass.data.AssignmentStore;
import edu.bsu.coursecompass.ui.PlannerView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import java.io.IOException;
import java.util.Objects;

/** Composition root: storage, application controller, and view are separate components. */
public final class CourseCompassApp extends Application {
    private PlannerView view;
    @Override public void start(Stage stage) {
        try {
            PlannerController controller = new PlannerController(new AssignmentStore(AssignmentStore.defaultPath()));
            view = new PlannerView(controller);
            Scene scene = new Scene(view, 1250, 860);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/course-compass.css")).toExternalForm());
            stage.setTitle("Course Compass — Local Final Version");
            stage.setMinWidth(1100); stage.setMinHeight(760); stage.setScene(scene); stage.show();
        } catch (IOException exception) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setHeaderText("Saved data could not be opened");
            alert.setContentText("The existing file has been preserved. Fix or restore it before restarting. " + exception.getMessage());
            alert.showAndWait(); Platform.exit();
        }
    }
    @Override public void stop() { if (view != null) view.close(); }
    public static void main(String[] arguments) { launch(arguments); }
}
