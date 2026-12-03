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
