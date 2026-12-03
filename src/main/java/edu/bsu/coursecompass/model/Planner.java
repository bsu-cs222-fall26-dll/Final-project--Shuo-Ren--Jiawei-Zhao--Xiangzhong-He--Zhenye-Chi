package edu.bsu.coursecompass.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.Set;
import java.util.stream.Collectors;

public final class Planner {
    private final List<Assignment> assignments = new ArrayList<>();
    private final List<PlanStep> steps = new ArrayList<>();

    public Planner() { }

    public Planner(List<Assignment> savedAssignments, List<PlanStep> savedSteps) {
        assignments.addAll(savedAssignments);
        for (PlanStep step : savedSteps) {
            if (findAssignment(step.assignmentId()) != null) {
                steps.add(step);
            }
        }
    }

    public Assignment addManual(AssignmentDetails details) {
        Assignment assignment = new Assignment(UUID.randomUUID().toString(), details, Assignment.Source.MANUAL);
        assignments.add(assignment);
        return assignment;
    }

    public void upsertCanvas(List<Assignment> incoming) {
        if (incoming.stream().anyMatch(assignment -> assignment.source() != Assignment.Source.CANVAS)) {
            throw new IllegalArgumentException("Canvas sync received a non-Canvas assignment.");
        }
        for (Assignment assignment : incoming) {
            if (assignment.source() != Assignment.Source.CANVAS) {
                throw new IllegalArgumentException("Canvas sync received a non-Canvas assignment.");
            }
            assignments.removeIf(existing -> existing.id().equals(assignment.id()));
            assignments.add(assignment);
        }
    }

    public void importCanvasSelection(List<Assignment> selected, boolean replacePrevious) {
        if (selected.stream().anyMatch(assignment -> assignment.source() != Assignment.Source.CANVAS)) {
            throw new IllegalArgumentException("Canvas selection contains a non-Canvas assignment.");
        }
        Set<String> keep = selected.stream().map(Assignment::id).collect(Collectors.toSet());
        if (replacePrevious) {
            List<String> remove = assignments.stream()
                    .filter(item -> item.source() == Assignment.Source.CANVAS && !keep.contains(item.id()))
                    .map(Assignment::id).toList();
            remove.forEach(this::removeAssignment);
        }
        upsertCanvas(selected);
    }

    public void removeAssignment(String id) {
        assignments.removeIf(assignment -> assignment.id().equals(id));
        steps.removeIf(step -> step.assignmentId().equals(id));
    }

    public void updateManual(String id, AssignmentDetails details) {
        Assignment original = findAssignment(id);
        if (original == null || original.source() != Assignment.Source.MANUAL) {
            throw new IllegalArgumentException("Select a manual assignment to edit.");
        }
        assignments.set(assignments.indexOf(original), new Assignment(id, details, Assignment.Source.MANUAL));
    }

    public PlanStep addStep(String assignmentId, String text) {
        if (findAssignment(assignmentId) == null) {
            throw new NoSuchElementException("Select an assignment first.");
        }
        PlanStep step = new PlanStep(UUID.randomUUID().toString(), new PlanStep.Details(assignmentId, text, false));
        steps.add(step);
        return step;
    }

    public void setStepCompleted(String stepId, boolean completed) {
        for (int index = 0; index < steps.size(); index++) {
            PlanStep step = steps.get(index);
            if (step.id().equals(stepId)) {
                steps.set(index, step.withCompleted(completed));
                return;
            }
        }
        throw new NoSuchElementException("Plan step not found.");
    }

    public void removeStep(String stepId) {
        steps.removeIf(step -> step.id().equals(stepId));
    }

    public List<Assignment> assignments() {
        return assignments.stream()
                .sorted(Comparator.comparing(Assignment::dueDate,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Assignment::course)
                        .thenComparing(Assignment::title))
                .toList();
    }

    public List<PlanStep> steps() {
        return List.copyOf(steps);
    }

    public List<PlanStep> stepsFor(String assignmentId) {
        return steps.stream().filter(step -> step.assignmentId().equals(assignmentId)).toList();
    }

    private Assignment findAssignment(String id) {
        return assignments.stream().filter(assignment -> assignment.id().equals(id)).findFirst().orElse(null);
    }
}