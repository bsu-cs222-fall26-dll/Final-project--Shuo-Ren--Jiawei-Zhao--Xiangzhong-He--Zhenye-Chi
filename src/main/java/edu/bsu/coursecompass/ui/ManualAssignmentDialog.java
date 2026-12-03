package edu.bsu.coursecompass.ui;

import edu.bsu.coursecompass.model.Assignment;
import edu.bsu.coursecompass.model.AssignmentDetails;
import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import java.math.BigDecimal;
import java.util.Optional;

final class ManualAssignmentDialog {
    private ManualAssignmentDialog() { }

    static Optional<AssignmentDetails> edit(Window owner, Assignment assignment) {
        Dialog<AssignmentDetails> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Edit manual assignment");
        TextField course = new TextField(assignment.course());
        TextField title = new TextField(assignment.title());
        DatePicker due = new DatePicker(assignment.dueDate());
        due.setEditable(false);
        Button clearDate = new Button("No deadline");
        clearDate.setOnAction(event -> due.setValue(null));
        TextField points = new TextField(assignment.displayPoints());
        Label error = new Label();
        error.setWrapText(true);
        dialog.getDialogPane().setContent(new VBox(8, new Label("Class"), course,
                new Label("Assignment"), title, new Label("Due date (optional)"), due, clearDate,
                new Label("Points possible"), points, error));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Button save = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        java.util.concurrent.atomic.AtomicReference<AssignmentDetails> validated = new java.util.concurrent.atomic.AtomicReference<>();
        save.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                validated.set(AssignmentDetails.builder().course(course.getText()).title(title.getText())
                        .dueDate(due.getValue()).points(new BigDecimal(points.getText().strip())).build());
            } catch (IllegalArgumentException exception) {
                error.setText("Check the class, assignment name, and numeric points.");
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == ButtonType.OK ? validated.get() : null);
        return dialog.showAndWait();
    }
}
