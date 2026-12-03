package edu.bsu.coursecompass.application;
import edu.bsu.coursecompass.Fixtures;
import edu.bsu.coursecompass.data.PlannerRepository;
import edu.bsu.coursecompass.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PlannerControllerTest {
    private MemoryRepository repository;
    private PlannerController controller;
    @BeforeEach void setup() throws Exception { repository=new MemoryRepository(); controller=new PlannerController(repository); }
    @Test void reportsRemovedAssignmentCount() { assertEquals(1, controller.previewCleanup(keep()).assignments()); }
    @Test void reportsRemovedStepCount() { assertEquals(1, controller.previewCleanup(keep()).steps()); }
    @Test void previewNeverChangesState() {
        controller.previewCleanup(keep()); assertEquals(3, controller.assignments().size());
    }
    @Test void createsBackupBeforeDeletion() throws Exception {
        controller.importCanvas(keep(), true); assertEquals(3, repository.backedUp.assignments().size());
    }
    @Test void successfulReplacementIsSaved() throws Exception {
        controller.importCanvas(keep(), true); assertEquals(2, repository.saved.assignments().size());
    }
    @Test void backupFailureAbortsCleanup() {
        repository.failBackup=true; assertThrows(IOException.class, () -> controller.importCanvas(keep(), true));
    }
    @Test void backupFailureKeepsAllAssignments() throws Exception {
        repository.failBackup=true; attemptCleanup(); assertEquals(3, controller.assignments().size());
    }
    @Test void backupFailureNeverWritesReplacement() throws Exception {
        repository.failBackup=true; attemptCleanup(); assertEquals(0, repository.writes);
    }
    @Test void saveFailureKeepsOldState() throws Exception {
        repository.failSave=true; attemptCleanup(); assertEquals(3, controller.assignments().size());
    }
    @Test void saveFailureKeepsCompletedSteps() throws Exception {
        repository.failSave=true; attemptCleanup(); assertTrue(controller.stepsFor("keep").getFirst().completed());
    }
    @Test void failedManualSaveDoesNotAddUnsavedWork() {
        repository.failSave=true;
        try { controller.addManual(Fixtures.details("Unsaved")); } catch(IOException expected) { /* exercise failure */ }
        assertEquals(3, controller.assignments().size());
    }
    @Test void failedStepSaveDoesNotChangeProgress() {
        repository.failSave=true;
        try { controller.setStepCompleted(controller.stepsFor("keep").getFirst().id(), false); }
        catch(IOException expected) { /* exercise failure */ }
        assertTrue(controller.stepsFor("keep").getFirst().completed());
    }
    @Test void rejectsInvalidScoreText() {
        assertThrows(IllegalArgumentException.class, () -> controller.percentage("keep", "abc"));
    }
    @Test void rejectsUnknownAssignmentForScore() {
        assertThrows(IllegalArgumentException.class, () -> controller.percentage("missing", "5"));
    }
    @Test void scoreSimulationDoesNotChangePoints() {
        controller.percentage("keep", "7.5");
        assertEquals("10", controller.canvasAssignments().getFirst().displayPoints());
    }
    @Test void editsManualAssignmentWithoutChangingId() throws Exception {
        Assignment manual=controller.assignments().stream().filter(item -> item.source()==Assignment.Source.MANUAL)
                .findFirst().orElseThrow();
        controller.updateManual(manual.id(), Fixtures.details("Renamed"));
        assertEquals(manual.id(), controller.assignments().stream().filter(item -> item.title().equals("Renamed"))
                .findFirst().orElseThrow().id());
    }
    @Test void editingManualAssignmentPreservesSteps() throws Exception {
        Assignment manual=controller.assignments().stream().filter(item -> item.source()==Assignment.Source.MANUAL)
                .findFirst().orElseThrow();
        controller.addStep(manual.id(), "Keep this step");
        controller.updateManual(manual.id(), Fixtures.details("Renamed"));
        assertEquals(1, controller.stepsFor(manual.id()).size());
    }
    @Test void cannotEditImportedCanvasDetails() {
        assertThrows(IllegalArgumentException.class, () -> controller.updateManual("keep", Fixtures.details("Changed")));
    }
    @Test void failedEditSaveKeepsOriginalTitle() {
        Assignment manual=controller.assignments().stream().filter(item -> item.source()==Assignment.Source.MANUAL)
                .findFirst().orElseThrow();
        repository.failSave=true;
        try { controller.updateManual(manual.id(), Fixtures.details("Unsaved rename")); }
        catch(IOException expected) { /* original state is inspected below */ }
        assertEquals("Manual task", controller.assignments().stream().filter(item -> item.id().equals(manual.id()))
                .findFirst().orElseThrow().title());
    }
    private List<Assignment> keep() { return List.of(Fixtures.canvas("keep", "Updated")); }
    private void attemptCleanup() throws Exception {
        try { controller.importCanvas(keep(), true); } catch(IOException expected) { /* inspected by the caller */ }
    }
    private static final class MemoryRepository implements PlannerRepository {
        Planner saved=Fixtures.populated(); Planner backedUp;
        boolean failSave; boolean failBackup; int writes;
        public Planner load() { return saved; }
        public void save(Planner planner) throws IOException {
            if(failSave) throw new IOException("Simulated disk failure"); saved=planner; writes++;
        }
        public void backup(Planner planner) throws IOException {
            if(failBackup) throw new IOException("Simulated backup failure"); backedUp=planner;
        }
    }
}