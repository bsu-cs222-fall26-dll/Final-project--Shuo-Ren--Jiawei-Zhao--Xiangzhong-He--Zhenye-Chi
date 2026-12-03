package edu.bsu.coursecompass.model;

public record PlanStep(String id, Details details) {
    public record Details(String assignmentId, String text, boolean completed) {
        public Details {
            if (assignmentId == null || assignmentId.isBlank()) {
                throw new IllegalArgumentException("An assignment ID is required.");
            }
            if (text == null || text.isBlank()) throw new IllegalArgumentException("A study step needs a description.");
            text = text.strip();
        }
    }
    public PlanStep {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A study step ID is required.");
        java.util.Objects.requireNonNull(details, "Study step details are required.");
    }
    public String assignmentId() { return details.assignmentId(); }
    public String text() { return details.text(); }
    public boolean completed() { return details.completed(); }
    public PlanStep withCompleted(boolean value) {
        return new PlanStep(id, new Details(assignmentId(), text(), value));
    }
}