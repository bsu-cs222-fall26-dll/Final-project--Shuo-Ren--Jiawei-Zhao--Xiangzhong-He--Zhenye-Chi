package edu.bsu.coursecompass.ui;

import edu.bsu.coursecompass.application.PlannerController;
import edu.bsu.coursecompass.model.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.function.Function;

/** Displays controller state and forwards user actions; no file or HTTP access. */
public final class PlannerView extends BorderPane {
    @FunctionalInterface private interface Action { void run() throws IOException; }
    private final PlannerController controller;
    private final CanvasPane canvas;
    private final TableView<Assignment> table = new TableView<>();
    private final TextField courseFilter = new TextField();
    private final TextField titleFilter = new TextField();
    private final Label count = new Label();
    private final Label status = new Label("Ready. Changes are saved automatically on this computer.");
    private final Label stepHeading = new Label("STUDY STEPS");
    private final VBox steps = new VBox(8);
    private final TextField stepText = new TextField();
    private final Button addStep = new Button("Add Step");
    private final TextField score = new TextField();
    private final Button calculate = new Button("Calculate");
    private final Label result = new Label("Select an assignment to calculate a what-if percentage.");

    public PlannerView(PlannerController controller) {
        this.controller = controller;
        canvas = new CanvasPane(controller, this::refresh);
        setTop(top());
        setCenter(workspace());
        status.getStyleClass().add("status"); status.setWrapText(true); setBottom(status);
        refresh();
    }

    private VBox top() {
        Label title = new Label("COURSE COMPASS"); title.getStyleClass().add("title");
        Label subtitle = new Label("Assignments · Study steps · Canvas · What-if scores");
        VBox heading = new VBox(6, title, subtitle); heading.getStyleClass().add("heading");
        return new VBox(heading, canvas, manualForm());
    }

    private VBox manualForm() {
        TextField course = field("Class / course");
        TextField title = field("Assignment name");
        DatePicker due = new DatePicker(); due.setPromptText("Due date (optional)"); due.setEditable(false);
        TextField points = field("Points possible"); points.setText("100");
        Button add = new Button("Add Assignment"); add.getStyleClass().add("primary-button");
        add.setOnAction(event -> act(() -> {
            AssignmentDetails details = AssignmentDetails.builder().course(course.getText()).title(title.getText())
                    .dueDate(due.getValue()).points(parsePoints(points.getText())).build();
            controller.addManual(details);
            title.clear();
            courseFilter.clear(); titleFilter.clear();
        }));
        HBox fields = new HBox(10, course, title, due, points, add);
        HBox.setHgrow(course, Priority.ALWAYS); HBox.setHgrow(title, Priority.ALWAYS);
        points.setPrefWidth(110);
        VBox form = new VBox(9, new Label("ADD A NEW ASSIGNMENT"), fields);
        form.getStyleClass().add("entry-form"); return form;
    }

    private static BigDecimal parsePoints(String text) {
        try { return new BigDecimal(text.strip()); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("Enter numeric points possible."); }
    }

    private SplitPane workspace() {
        SplitPane split = new SplitPane(assignmentArea(), studyArea()); split.setDividerPositions(0.65); return split;
    }

    private VBox assignmentArea() {
        Label heading = new Label("YOUR ASSIGNMENTS"); heading.getStyleClass().add("section-title");
        courseFilter.setPromptText("Find by class"); titleFilter.setPromptText("Find by assignment name");
        courseFilter.textProperty().addListener((value, before, after) -> refresh());
        titleFilter.textProperty().addListener((value, before, after) -> refresh());
        Button clear = new Button("Clear Search");
        clear.setOnAction(event -> { courseFilter.clear(); titleFilter.clear(); });
        table.getColumns().add(column("Class", Assignment::course));
        table.getColumns().add(column("Assignment", Assignment::title));
        table.getColumns().add(column("Due date", item -> item.dueDate() == null ? "No deadline" : item.dueDate().toString()));
        table.getColumns().add(column("Points", Assignment::displayPoints));
        table.getColumns().add(column("Source", item -> item.source().name()));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No matching assignments. Add a task, import from Canvas, or clear the filters."));
        table.getSelectionModel().selectedItemProperty().addListener((value, before, after) -> selectionChanged());
        Button remove = new Button("Remove Selected");
        remove.setOnAction(event -> removeSelected());
        Button edit = new Button("Edit Manual Assignment");
        edit.setOnAction(event -> editSelected());
        VBox area = new VBox(10, heading, new HBox(10, courseFilter, titleFilter, clear), count, table, new HBox(10, edit, remove));
        area.getStyleClass().add("assignment-area"); VBox.setVgrow(table, Priority.ALWAYS); return area;
    }

    private VBox studyArea() {
        stepHeading.getStyleClass().add("section-title"); stepHeading.setWrapText(true);
        stepText.setPromptText("Describe one study step");
        addStep.setOnAction(event -> act(() -> {
            controller.addStep(selectedId(), stepText.getText()); stepText.clear();
        }));
        stepText.setOnAction(event -> addStep.fire());
        ScrollPane scroll = new ScrollPane(steps); scroll.setFitToWidth(true);
        Label scoreHeading = new Label("WHAT-IF ASSIGNMENT SCORE"); scoreHeading.getStyleClass().add("section-title");
        score.setPromptText("Expected score");
        calculate.setOnAction(event -> calculate()); score.setOnAction(event -> calculate());
        score.textProperty().addListener((value, before, after) -> result.setText("Enter a score, then Calculate."));
        result.setWrapText(true);
        VBox area = new VBox(12, stepHeading, new HBox(8, stepText, addStep), scroll,
                scoreHeading, new HBox(8, score, calculate), result,
                new Label("Assignment percentage only. No scores are sent to Canvas."));
        area.getStyleClass().add("plan-area"); area.setMinWidth(310); VBox.setVgrow(scroll, Priority.ALWAYS); return area;
    }

    private void removeSelected() {
        Assignment selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { status.setText("Select an assignment first."); return; }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(getScene().getWindow()); confirm.setHeaderText("Remove local assignment?");
        confirm.setContentText(selected.title() + " and its " + controller.stepsFor(selected.id()).size()
                + " study steps will be removed locally. Canvas is unchanged.");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            act(() -> controller.removeAssignment(selected.id()));
        }
    }

    private void editSelected() {
        Assignment selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || selected.source() != Assignment.Source.MANUAL) {
            status.setText("Select a manual assignment to edit. Canvas details are read-only.");
            return;
        }
        ManualAssignmentDialog.edit(getScene().getWindow(), selected)
                .ifPresent(details -> act(() -> controller.updateManual(selected.id(), details)));
    }

    private void selectionChanged() {
        Assignment selected = table.getSelectionModel().getSelectedItem();
        boolean available = selected != null;
        stepText.setDisable(!available); addStep.setDisable(!available);
        boolean scorable = available && selected.points().signum() > 0;
        score.setDisable(!scorable); calculate.setDisable(!scorable); score.clear();
        stepHeading.setText(available ? "STUDY STEPS — " + selected.title() : "STUDY STEPS");
        result.setText(!available ? "Select an assignment to calculate a what-if percentage."
                : scorable ? "Maximum points: " + selected.displayPoints() : "This assignment has no positive points possible.");
        steps.getChildren().clear();
        if (!available) { steps.getChildren().add(new Label("Select an assignment to plan your work.")); return; }
        controller.stepsFor(selected.id()).forEach(this::showStep);
    }

    private void showStep(PlanStep step) {
        CheckBox completed = new CheckBox(step.text()); completed.setSelected(step.completed()); completed.setWrapText(true);
        completed.setOnAction(event -> act(() -> controller.setStepCompleted(step.id(), completed.isSelected())));
        Button remove = new Button("×"); remove.getStyleClass().add("remove-step");
        remove.setOnAction(event -> act(() -> controller.removeStep(step.id())));
        HBox row = new HBox(8, completed, remove); row.getStyleClass().add("step-row");
        HBox.setHgrow(completed, Priority.ALWAYS); steps.getChildren().add(row);
    }

    private void calculate() {
        if (calculate.isDisabled()) return;
        try { result.setText("What-if: " + controller.percentage(selectedId(), score.getText()).toPlainString() + "%"); }
        catch (IllegalArgumentException exception) { result.setText(exception.getMessage()); }
    }

    private String selectedId() {
        Assignment selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) throw new IllegalArgumentException("Select an assignment first.");
        return selected.id();
    }

    private void act(Action action) {
        try { action.run(); status.setText("Saved on this computer. Canvas is unchanged."); }
        catch (IOException exception) { status.setText("Save failed. Previous data is kept. " + exception.getMessage()); }
        catch (IllegalArgumentException | java.util.NoSuchElementException exception) { status.setText(exception.getMessage()); }
        refresh();
    }

    private void refresh() {
        Assignment previous = table.getSelectionModel().getSelectedItem();
        var matching = controller.search(new AssignmentSearch.Query(courseFilter.getText(), titleFilter.getText()));
        table.setItems(FXCollections.observableArrayList(matching));
        if (previous != null) matching.stream().filter(item -> item.id().equals(previous.id()))
                .findFirst().ifPresent(item -> table.getSelectionModel().select(item));
        count.setText("Showing " + matching.size() + " of " + controller.assignments().size() + " saved assignments");
        selectionChanged();
    }

    private static TableColumn<Assignment, String> column(String name, Function<Assignment, String> text) {
        TableColumn<Assignment, String> column = new TableColumn<>(name);
        column.setCellValueFactory(cell -> new SimpleStringProperty(text.apply(cell.getValue()))); return column;
    }
    private static TextField field(String prompt) { TextField field = new TextField(); field.setPromptText(prompt); return field; }
    public void close() { canvas.clearCredentials(); }
}
