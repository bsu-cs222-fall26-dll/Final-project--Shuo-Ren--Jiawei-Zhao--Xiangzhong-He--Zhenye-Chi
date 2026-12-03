package edu.bsu.coursecompass.application;

import edu.bsu.coursecompass.data.PlannerRepository;
import edu.bsu.coursecompass.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Application actions commit in memory only after persistence succeeds. No UI dependencies. */
public final class PlannerController {
    public record Cleanup(int assignments, int steps) { }
    private final PlannerRepository repository;
    private Planner planner;

    public PlannerController(PlannerRepository repository) throws IOException {
        this.repository = repository;
        planner = repository.load();
    }

    public List<Assignment> assignments() { return planner.assignments(); }
    public List<PlanStep> stepsFor(String id) { return planner.stepsFor(id); }
    public List<Assignment> search(AssignmentSearch.Query query) {
        return AssignmentSearch.matching(planner.assignments(), query);
    }
    public List<Assignment> canvasAssignments() {
        return assignments().stream().filter(item -> item.source() == Assignment.Source.CANVAS).toList();
    }
    public void addManual(AssignmentDetails details) throws IOException {
        change(updated -> updated.addManual(details));
    }
    public void removeAssignment(String id) throws IOException { change(updated -> updated.removeAssignment(id)); }
    public void updateManual(String id, AssignmentDetails details) throws IOException {
        change(updated -> updated.updateManual(id, details));
    }
    public void addStep(String id, String text) throws IOException { change(updated -> updated.addStep(id, text)); }
    public void setStepCompleted(String id, boolean completed) throws IOException {
        change(updated -> updated.setStepCompleted(id, completed));
    }
    public void removeStep(String id) throws IOException { change(updated -> updated.removeStep(id)); }

    public Cleanup previewCleanup(List<Assignment> selected) {
        Set<String> keep = selected.stream().map(Assignment::id).collect(Collectors.toSet());
        List<Assignment> removed = canvasAssignments().stream().filter(item -> !keep.contains(item.id())).toList();
        int steps = removed.stream().mapToInt(item -> planner.stepsFor(item.id()).size()).sum();
        return new Cleanup(removed.size(), steps);
    }

    public void importCanvas(List<Assignment> selected, boolean replacePrevious) throws IOException {
        Planner updated = copy();
        updated.importCanvasSelection(selected, replacePrevious);
        if (replacePrevious && previewCleanup(selected).assignments() > 0) repository.backup(planner);
        repository.save(updated);
        planner = updated;
    }

    public BigDecimal percentage(String assignmentId, String score) {
        Assignment selected = assignments().stream().filter(item -> item.id().equals(assignmentId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Select an assignment first."));
        BigDecimal earned;
        try { earned = new BigDecimal(score.strip()); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("Enter a valid numeric score."); }
        return WhatIfScoreCalculator.percentage(earned, selected.points());
    }

    private Planner copy() { return new Planner(planner.assignments(), planner.steps()); }
    private void change(Consumer<Planner> action) throws IOException {
        Planner updated = copy();
        action.accept(updated);
        repository.save(updated);
        planner = updated;
    }
}
