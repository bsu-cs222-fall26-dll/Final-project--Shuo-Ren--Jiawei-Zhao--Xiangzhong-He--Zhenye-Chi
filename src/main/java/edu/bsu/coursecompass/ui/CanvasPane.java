package edu.bsu.coursecompass.ui;

import edu.bsu.coursecompass.application.PlannerController;
import edu.bsu.coursecompass.canvas.CanvasClient;
import edu.bsu.coursecompass.model.Assignment;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.io.IOException;
import java.util.List;

final class CanvasPane extends VBox {
    private final PlannerController controller;
    private final Runnable refreshed;
    private final TextField url = new TextField("https://bsu.instructure.com");
    private final PasswordField token = new PasswordField();
    private final Button test = new Button("Test Connection");
    private final Button choose = new Button("Choose Canvas Assignments");
    private final Button saved = new Button("Choose Saved Canvas Tasks");
    private final Label message = new Label("Optional: connect to Canvas, or add assignments manually below.");
    private CanvasClient connected;
    private boolean busy;

    CanvasPane(PlannerController controller, Runnable refreshed) {
        super(9);
        this.controller = controller;
        this.refreshed = refreshed;
        getStyleClass().add("canvas-panel");
        url.setPromptText("Canvas URL");
        token.setPromptText("Canvas token (kept in memory only)");
        HBox.setHgrow(url, Priority.ALWAYS);
        HBox.setHgrow(token, Priority.ALWAYS);
        message.setWrapText(true);
        getChildren().addAll(new Label("CANVAS CONNECTION"), new HBox(10, url, token),
                new HBox(10, test, choose, saved), message);
        test.setOnAction(event -> connect());
        choose.setOnAction(event -> chooseCourses());
        saved.setOnAction(event -> chooseSaved());
        url.textProperty().addListener((value, before, after) -> invalidate());
        token.textProperty().addListener((value, before, after) -> invalidate());
        updateControls();
    }

    private void invalidate() {
        connected = null;
        message.setText("URL or token changed. Test the connection again.");
        updateControls();
    }

    private void connect() {
        try {
            CanvasClient candidate = new CanvasClient(url.getText(), token.getText());
            connected = null;
            setBusy("Checking Canvas account...");
            BackgroundRequest.run(candidate::checkConnection, account -> {
                connected = candidate;
                finish("Connected as " + account.name() + " / ID " + account.userId()
                        + " / " + account.courseCount() + " accessible student courses.");
            }, this::failed);
        } catch (IllegalArgumentException exception) { failed(exception); }
    }

    private void chooseCourses() {
        CanvasClient client = connected;
        if (client == null) return;
        setBusy("Loading course names and terms...");
        BackgroundRequest.run(client::fetchCourses, courses -> {
            finish("Choose courses. No local data has changed.");
            CanvasSelectionDialog.chooseCourses(getScene().getWindow(), courses)
                    .ifPresent(selected -> loadAssignments(client, selected));
        }, this::failed);
    }

    private void loadAssignments(CanvasClient client, List<CanvasClient.Course> courses) {
        setBusy("Loading assignments for selected courses...");
        BackgroundRequest.run(() -> client.fetchAssignments(courses), assignments -> {
            finish("Choose assignments. Nothing is saved until you confirm.");
            CanvasSelectionDialog.chooseAssignments(getScene().getWindow(), assignments, false)
                    .ifPresent(this::saveSelection);
        }, this::failed);
    }

    private void chooseSaved() {
        List<Assignment> assignments = controller.canvasAssignments();
        if (assignments.isEmpty()) { message.setText("There are no saved Canvas assignments to clean up."); return; }
        CanvasSelectionDialog.chooseAssignments(getScene().getWindow(), assignments, true)
                .ifPresent(this::saveSelection);
    }

    private void saveSelection(CanvasSelectionDialog.ImportChoice choice) {
        PlannerController.Cleanup removal = controller.previewCleanup(choice.assignments());
        if (choice.replacePrevious() && removal.assignments() > 0 && !confirmCleanup(removal)) {
            message.setText("Cleanup cancelled. No data changed.");
            return;
        }
        try {
            controller.importCanvas(choice.assignments(), choice.replacePrevious());
            refreshed.run();
            message.setText("Saved selection. Manual tasks and progress for kept tasks are preserved. Canvas is unchanged.");
        } catch (IOException | IllegalArgumentException exception) { failed(exception); }
    }

    private boolean confirmCleanup(PlannerController.Cleanup removal) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(getScene().getWindow());
        alert.setHeaderText("Confirm cleanup of saved Canvas tasks");
        alert.setContentText("Remove " + removal.assignments() + " Canvas assignments and " + removal.steps()
                + " local study steps? A backup must succeed first. Manual tasks and kept tasks remain unchanged.");
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void setBusy(String text) { busy = true; message.setText(text); updateControls(); }
    private void finish(String text) { busy = false; message.setText(text); updateControls(); }
    private void failed(Throwable failure) {
        finish("Action failed. Existing local data is unchanged. " + failure.getMessage());
    }
    private void updateControls() {
        url.setDisable(busy); token.setDisable(busy); test.setDisable(busy);
        choose.setDisable(busy || connected == null); saved.setDisable(busy);
    }
    void clearCredentials() { connected = null; token.clear(); }
}
