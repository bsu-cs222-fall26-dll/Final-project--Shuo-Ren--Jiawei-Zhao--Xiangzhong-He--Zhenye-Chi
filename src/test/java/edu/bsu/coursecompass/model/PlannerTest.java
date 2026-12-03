package edu.bsu.coursecompass.model;
import edu.bsu.coursecompass.Fixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PlannerTest {
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings={" ", "\t"})
    void rejectsBlankTitle(String title) {
        assertThrows(IllegalArgumentException.class, () -> Fixtures.details(title));
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings={" ", "\t"})
    void rejectsBlankCourse(String course) {
        assertThrows(IllegalArgumentException.class, () -> AssignmentDetails.builder().course(course).title("Task").build());
    }
    @Test void rejectsNegativePoints() {
        assertThrows(IllegalArgumentException.class, () -> AssignmentDetails.builder().course("CS").title("Task")
                .points(new BigDecimal("-1")).build());
    }
    @Test void acceptsUndatedManualWork() {
        assertNull(new Planner().addManual(Fixtures.details("Undated")).dueDate());
    }
    @Test void assignsDistinctManualIds() {
        Planner planner = new Planner();
        Assignment first = planner.addManual(Fixtures.details("One"));
        assertNotEquals(first.id(), planner.addManual(Fixtures.details("Two")).id());
    }
    @Test void sortsDatedAssignmentsBeforeUndated() {
        Planner planner = new Planner(); planner.addManual(Fixtures.details("Undated"));
        planner.addManual(AssignmentDetails.builder().course("CS").title("Dated").dueDate(LocalDate.of(2026,12,3)).build());
        assertEquals("Dated", planner.assignments().getFirst().title());
    }
    @Test void rejectsStepWithoutAssignment() {
        assertThrows(java.util.NoSuchElementException.class, () -> new Planner().addStep("missing", "Read"));
    }
    @Test void rejectsBlankStep() {
        assertThrows(IllegalArgumentException.class, () -> Fixtures.populated().addStep("keep", " "));
    }
    @Test void canUndoStepCompletion() {
        Planner planner=Fixtures.populated(); PlanStep step=planner.stepsFor("keep").getFirst();
        planner.setStepCompleted(step.id(), false);
        assertFalse(planner.stepsFor("keep").getFirst().completed());
    }
    @Test void stepRemovalDoesNotAffectOtherAssignments() {
        Planner planner=Fixtures.populated(); planner.removeStep(planner.stepsFor("old").getFirst().id());
        assertEquals(1, planner.stepsFor("keep").size());
    }
    @Test void assignmentDeletionCascadesToItsSteps() {
        Planner planner=Fixtures.populated(); planner.removeAssignment("old");
        assertTrue(planner.stepsFor("old").isEmpty());
    }
    @Test void additiveImportPreservesExistingCanvasTasks() {
        Planner planner=Fixtures.populated(); planner.importCanvasSelection(List.of(Fixtures.canvas("new", "New")), false);
        assertEquals(4, planner.assignments().size());
    }
    @Test void replacementPreservesManualTasks() {
        Planner planner=Fixtures.populated(); planner.importCanvasSelection(List.of(Fixtures.canvas("keep", "Updated")), true);
        assertEquals(1, planner.assignments().stream().filter(item -> item.source()==Assignment.Source.MANUAL).count());
    }
    @Test void replacementPreservesKeptProgress() {
        Planner planner=Fixtures.populated(); planner.importCanvasSelection(List.of(Fixtures.canvas("keep", "Updated")), true);
        assertTrue(planner.stepsFor("keep").getFirst().completed());
    }
    @Test void replacementRemovesOldSteps() {
        Planner planner=Fixtures.populated(); planner.importCanvasSelection(List.of(Fixtures.canvas("keep", "Updated")), true);
        assertTrue(planner.stepsFor("old").isEmpty());
    }
    @Test void refreshDoesNotDuplicateAssignment() {
        Planner planner=Fixtures.populated(); planner.upsertCanvas(List.of(Fixtures.canvas("keep", "Updated")));
        assertEquals(3, planner.assignments().size());
    }
    @Test void rejectsNonCanvasDataBeforeReplacement() {
        Planner planner=Fixtures.populated(); Assignment manual=planner.assignments().stream()
                .filter(item -> item.source()==Assignment.Source.MANUAL).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> planner.importCanvasSelection(List.of(manual), true));
    }
}