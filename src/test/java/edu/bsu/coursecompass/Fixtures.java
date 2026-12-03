package edu.bsu.coursecompass;
import edu.bsu.coursecompass.model.*;
import java.math.BigDecimal;

public final class Fixtures {
    private Fixtures() { }
    public static AssignmentDetails details(String title) {
        return AssignmentDetails.builder().course("CS222").title(title).points(BigDecimal.TEN).build();
    }
    public static Assignment canvas(String id, String title) {
        return new Assignment(id, details(title), Assignment.Source.CANVAS);
    }
    public static Planner populated() {
        Planner planner = new Planner();
        planner.addManual(details("Manual task"));
        planner.upsertCanvas(java.util.List.of(canvas("keep", "Current task"), canvas("old", "Old task")));
        PlanStep kept = planner.addStep("keep", "Completed work");
        planner.setStepCompleted(kept.id(), true);
        planner.addStep("old", "Remove this step");
        return planner;
    }
}