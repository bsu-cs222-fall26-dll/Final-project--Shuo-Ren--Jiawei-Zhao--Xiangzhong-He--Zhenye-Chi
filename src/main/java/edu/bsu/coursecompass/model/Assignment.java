package edu.bsu.coursecompass.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record Assignment(String id, AssignmentDetails details, Source source) {
    public enum Source { MANUAL, CANVAS }
    public Assignment {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Assignment ID is required.");
        Objects.requireNonNull(details, "Assignment details are required.");
        Objects.requireNonNull(source, "Assignment source is required.");
    }
    public String course() { return details.course(); }
    public String title() { return details.title(); }
    public LocalDate dueDate() { return details.dueDate(); }
    public BigDecimal points() { return details.points(); }
    public String displayPoints() { return points().toPlainString(); }
}