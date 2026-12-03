package edu.bsu.coursecompass.data;
import edu.bsu.coursecompass.Fixtures;
import edu.bsu.coursecompass.application.PlannerController;
import edu.bsu.coursecompass.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AssignmentStoreTest {
    @TempDir Path directory;
    private AssignmentStore store() { return new AssignmentStore(directory.resolve("assignments.xml")); }
    private Planner restored() throws Exception { store().save(Fixtures.populated()); return store().load(); }
    @Test void missingFileStartsEmpty() throws Exception { assertTrue(store().load().assignments().isEmpty()); }
    @Test void restoresAssignments() throws Exception { assertEquals(3, restored().assignments().size()); }
    @Test void restoresCompletedSteps() throws Exception { assertTrue(restored().stepsFor("keep").getFirst().completed()); }
    @Test void restoresUndatedWork() throws Exception { assertNull(restored().assignments().getFirst().dueDate()); }
    @Test void preservesIdsAcrossRestart() throws Exception {
        assertEquals("keep", restored().assignments().stream().filter(item -> item.title().equals("Current task")).findFirst().orElseThrow().id());
    }
    @Test void corruptedFileIsReported() throws Exception {
        Files.writeString(directory.resolve("assignments.xml"), "damaged data");
        assertThrows(IOException.class, () -> store().load());
    }
    @Test void corruptedFileIsNotOverwritten() throws Exception {
        Path file=directory.resolve("assignments.xml"); Files.writeString(file, "damaged data");
        try { new PlannerController(store()); } catch(IOException expected) { /* startup must abort */ }
        assertEquals("damaged data", Files.readString(file));
    }
    @Test void backupRestoresThePreCleanupData() throws Exception {
        store().save(Fixtures.populated());
        PlannerController controller=new PlannerController(store());
        controller.importCanvas(List.of(Fixtures.canvas("keep", "Updated")), true);
        assertEquals(3, new AssignmentStore(directory.resolve("assignments-before-cleanup.xml")).load().assignments().size());
    }
    @Test void restartRestoresPostCleanupState() throws Exception {
        store().save(Fixtures.populated());
        new PlannerController(store()).importCanvas(List.of(Fixtures.canvas("keep", "Updated")), true);
        assertEquals(2, new PlannerController(store()).assignments().size());
    }
    @Test void missingRecordCountsAreReported() throws Exception {
        Path file=directory.resolve("assignments.xml");
        try(var output=Files.newOutputStream(file)) { new java.util.Properties().storeToXML(output,"Invalid incomplete file"); }
        assertThrows(IOException.class, () -> store().load());
    }
    @Test void negativeRecordCountsAreReported() throws Exception {
        Path file=directory.resolve("assignments.xml"); java.util.Properties values=new java.util.Properties();
        values.setProperty("assignments.count","-1"); values.setProperty("steps.count","0");
        try(var output=Files.newOutputStream(file)) { values.storeToXML(output,"Invalid counts"); }
        assertThrows(IOException.class, () -> store().load());
    }
    @Test void backupContainsStepProgress() throws Exception {
        store().backup(Fixtures.populated());
        assertTrue(new AssignmentStore(directory.resolve("assignments-before-cleanup.xml")).load().stepsFor("keep").getFirst().completed());
    }
}
