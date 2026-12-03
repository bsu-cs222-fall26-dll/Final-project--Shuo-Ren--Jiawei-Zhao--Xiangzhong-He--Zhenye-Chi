package edu.bsu.coursecompass.ui;

import edu.bsu.coursecompass.canvas.CanvasClient.Course;
import edu.bsu.coursecompass.model.Assignment;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/** Selection only: opening, searching, and cancelling never change saved data. */
final class CanvasSelectionDialog {
    record ImportChoice(List<Assignment> assignments, boolean replacePrevious) { }

    static Optional<List<Course>> chooseCourses(Window owner, List<Course> courses) {
        Picker<Course> picker = new Picker<>(courses, new Rules<>(Course::term,
                course -> course.name() + " " + course.term(), course -> !course.concluded()),
                new Labels("All terms", "Search course name or term", "Include concluded courses"));
        picker.column("Course", 520, Course::name);
        picker.column("Term", 200, Course::term);
        picker.column("Status", 120, course -> course.concluded() ? "Concluded" : "Available");
        Dialog<List<Course>> dialog = dialog(owner, new DialogContent("1  Choose Canvas courses", picker,
                "Choose your current term and tick only the courses you want. Nothing is imported yet."));
        ButtonType next = new ButtonType("Load Assignments", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(next, ButtonType.CANCEL);
        picker.requireSelection((Button) dialog.getDialogPane().lookupButton(next));
        dialog.setResultConverter(button -> button == next ? picker.selected() : null);
        return dialog.showAndWait();
    }

    static Optional<ImportChoice> chooseAssignments(Window owner, List<Assignment> assignments,
                                                   boolean manageSaved) {
        Picker<Assignment> picker = new Picker<>(assignments, new Rules<>(Assignment::course,
                assignment -> assignment.title() + " " + assignment.course(),
                assignment -> assignment.dueDate() == null || !assignment.dueDate().isBefore(LocalDate.now())),
                new Labels("All classes", "Search assignment or class name", "Include past-due assignments"));
        picker.selectAll(manageSaved);
        picker.column("Class", 280, Assignment::course);
        picker.column("Assignment", 370, Assignment::title);
        picker.column("Due Date", 115, assignment -> assignment.dueDate() == null
                ? "No due date" : assignment.dueDate().toString());
        picker.column("Points", 70, Assignment::displayPoints);
        Dialog<ImportChoice> dialog = dialog(owner, new DialogContent(
                manageSaved ? "Choose saved Canvas assignments to keep" : "2  Choose assignments to import", picker,
                manageSaved
                        ? "Only checked Canvas assignments will be kept. Use Clear All, then tick what you want. Manual tasks are kept."
                        : "Only checked assignments will be added or updated. Past-due work is hidden until you include it."));
        CheckBox replace = new CheckBox("Replace previous Canvas imports with this selection (manual tasks are kept)");
        replace.setSelected(manageSaved);
        replace.setDisable(manageSaved);
        picker.getChildren().add(replace);
        Label note = new Label("Removing an old import also removes its local study steps. You will confirm removals before saving.");
        note.setWrapText(true);
        picker.getChildren().add(note);
        ButtonType save = new ButtonType(manageSaved ? "Keep Selected" : "Import Selected", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        if (!manageSaved) picker.requireSelection((Button) dialog.getDialogPane().lookupButton(save));
        dialog.setResultConverter(button -> button == save
                ? new ImportChoice(picker.selected(), replace.isSelected()) : null);
        return dialog.showAndWait();
    }

    private record DialogContent(String title, VBox content, String hint) { }
    private record Rules<T>(Function<T, String> category, Function<T, String> text, Predicate<T> recent) { }
    private record Labels(String allCategories, String prompt, String includeLabel) { }

    private static <T> Dialog<T> dialog(Window owner, DialogContent content) {
        Dialog<T> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(content.title());
        dialog.setHeaderText(content.hint());
        dialog.setResizable(true);
        dialog.getDialogPane().setContent(content.content());
        dialog.getDialogPane().setPrefSize(1000, 650);
        return dialog;
    }

    private static final class Picker<T> extends VBox {
        private final List<T> all;
        private final Map<T, BooleanProperty> checks = new LinkedHashMap<>();
        private final TableView<T> table = new TableView<>();
        private final Label counts = new Label();
        private Button accept;

        private final CheckBox includeOld = new CheckBox();
        Picker(List<T> items, Rules<T> rules, Labels labels) {
            Function<T, String> category = rules.category();
            Function<T, String> text = rules.text();
            Predicate<T> recent = rules.recent();
            String allCategories = labels.allCategories();
            all = List.copyOf(items);
            setSpacing(10);
            setPadding(new Insets(8));
            for (T item : all) {
                BooleanProperty checked = new SimpleBooleanProperty(false);
                checks.put(item, checked);
                checked.addListener((observable, oldValue, newValue) -> updateCounts());
            }
            ComboBox<String> categories = new ComboBox<>();
            categories.getItems().add(allCategories);
            categories.getItems().addAll(all.stream().map(category).distinct()
                    .sorted(String.CASE_INSENSITIVE_ORDER).toList());
            categories.setValue(allCategories);
            categories.setPrefWidth(340);
            TextField search = new TextField();
            search.setPromptText(labels.prompt());
            HBox.setHgrow(search, Priority.ALWAYS);
            includeOld.setText(labels.includeLabel());
            Runnable filter = () -> {
                String query = search.getText().strip().toLowerCase(Locale.ROOT);
                String selectedCategory = categories.getValue();
                table.getItems().setAll(all.stream().filter(item ->
                        (allCategories.equals(selectedCategory) || category.apply(item).equals(selectedCategory))
                                && (includeOld.isSelected() || recent.test(item))
                                && text.apply(item).toLowerCase(Locale.ROOT).contains(query)).toList());
                updateCounts();
            };
            categories.valueProperty().addListener((observable, oldValue, newValue) -> filter.run());
            search.textProperty().addListener((observable, oldValue, newValue) -> filter.run());
            includeOld.selectedProperty().addListener((observable, oldValue, newValue) -> filter.run());
            table.setEditable(true);
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            table.setPlaceholder(new Label("No matching items. Change the term, search, or date filter."));
            TableColumn<T, Boolean> tick = new TableColumn<>("Keep");
            tick.setCellValueFactory(data -> checks.get(data.getValue()));
            tick.setCellFactory(CheckBoxTableCell.forTableColumn(tick));
            tick.setPrefWidth(55);
            tick.setMaxWidth(65);
            tick.setSortable(false);
            table.getColumns().add(tick);
            Button selectVisible = new Button("Select Visible");
            selectVisible.setOnAction(event -> table.getItems().forEach(item -> checks.get(item).set(true)));
            Button clearVisible = new Button("Clear Visible");
            clearVisible.setOnAction(event -> table.getItems().forEach(item -> checks.get(item).set(false)));
            Button clearAll = new Button("Clear All");
            clearAll.setOnAction(event -> checks.values().forEach(checked -> checked.set(false)));
            Label selectionHint = new Label("Selections stay checked when hidden by a filter. Clear All clears every selection.");
            selectionHint.setWrapText(true);
            getChildren().addAll(new HBox(10, categories, search), includeOld,
                    new HBox(10, selectVisible, clearVisible, clearAll), counts, selectionHint, table);
            VBox.setVgrow(table, Priority.ALWAYS);
            filter.run();
        }

        void selectAll(boolean selected) {
            checks.values().forEach(checked -> checked.set(selected));
            includeOld.setSelected(selected);
        }

        void column(String heading, double width, Function<T, String> text) {
            TableColumn<T, String> column = new TableColumn<>(heading);
            column.setPrefWidth(width);
            column.setCellValueFactory(data -> new SimpleStringProperty(text.apply(data.getValue())));
            table.getColumns().add(column);
        }

        List<T> selected() {
            return all.stream().filter(item -> checks.get(item).get()).toList();
        }

        void requireSelection(Button button) {
            accept = button;
            updateCounts();
        }

        private void updateCounts() {
            long count = checks.values().stream().filter(BooleanProperty::get).count();
            counts.setText(table.getItems().size() + " visible / " + all.size() + " total    " + count + " selected");
            if (accept != null) accept.setDisable(count == 0);
        }
    }
}
