package edu.bsu.coursecompass.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Values entered together; the builder keeps call sites readable. */
public final class AssignmentDetails {
    private final String course;
    private final String title;
    private final LocalDate dueDate;
    private final BigDecimal points;

    private AssignmentDetails(Builder builder) {
        course = requireText(builder.course, "Course");
        title = requireText(builder.title, "Assignment title");
        dueDate = builder.dueDate;
        points = Objects.requireNonNull(builder.points, "Points are required.").stripTrailingZeros();
        if (points.signum() < 0) throw new IllegalArgumentException("Points cannot be negative.");
    }

    public String course() { return course; }
    public String title() { return title; }
    public LocalDate dueDate() { return dueDate; }
    public BigDecimal points() { return points; }
    public static Builder builder() { return new Builder(); }

    private static String requireText(String text, String label) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException(label + " cannot be blank.");
        return text.strip();
    }

    public static final class Builder {
        private String course;
        private String title;
        private LocalDate dueDate;
        private BigDecimal points = BigDecimal.ZERO;
        private Builder() { }
        public Builder course(String value) { course = value; return this; }
        public Builder title(String value) { title = value; return this; }
        public Builder dueDate(LocalDate value) { dueDate = value; return this; }
        public Builder points(BigDecimal value) { points = value; return this; }
        public AssignmentDetails build() { return new AssignmentDetails(this); }
    }
}