package edu.bsu.coursecompass.data;

import edu.bsu.coursecompass.model.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** Compatible XML persistence, independent of the interface and Canvas credentials. */
public final class AssignmentStore implements PlannerRepository {
    private final Path file;
    public AssignmentStore(Path file) { this.file = file; }

    public static Path defaultPath() {
        String configured = System.getProperty("coursecompass.dataDir");
        if (configured != null && !configured.isBlank()) return Path.of(configured).resolve("assignments.xml");
        String local = System.getenv("LOCALAPPDATA");
        Path root = local == null || local.isBlank() ? Path.of(System.getProperty("user.home")) : Path.of(local);
        return root.resolve("CourseCompass").resolve("assignments.xml");
    }

    @Override public Planner load() throws IOException {
        if (!Files.exists(file)) return new Planner();
        Properties values = new Properties();
        try (InputStream input = Files.newInputStream(file)) { values.loadFromXML(input); }
        try {
            List<Assignment> assignments = readAssignments(values);
            List<PlanStep> steps = readSteps(values);
            validateReferences(assignments, steps);
            return new Planner(assignments, steps);
        } catch (RuntimeException exception) {
            throw new IOException("Saved assignment data could not be read: " + file, exception);
        }
    }

    private List<Assignment> readAssignments(Properties values) {
        List<Assignment> assignments = new ArrayList<>();
        for (int index = 0; index < count(values, "assignments.count"); index++) {
            String prefix = "assignment." + index + ".";
            String date = required(values, prefix + "due");
            AssignmentDetails details = AssignmentDetails.builder().course(required(values, prefix + "course"))
                    .title(required(values, prefix + "title")).dueDate(date.isBlank() ? null : LocalDate.parse(date))
                    .points(new BigDecimal(required(values, prefix + "points"))).build();
            assignments.add(new Assignment(required(values, prefix + "id"), details,
                    Assignment.Source.valueOf(required(values, prefix + "source"))));
        }
        return assignments;
    }

    private List<PlanStep> readSteps(Properties values) {
        List<PlanStep> steps = new ArrayList<>();
        for (int index = 0; index < count(values, "steps.count"); index++) {
            String prefix = "step." + index + ".";
            String completed = required(values, prefix + "completed");
            if (!completed.equals("true") && !completed.equals("false")) {
                throw new IllegalArgumentException("Invalid study-step completion value.");
            }
            PlanStep.Details details = new PlanStep.Details(required(values, prefix + "assignmentId"),
                    required(values, prefix + "text"), Boolean.parseBoolean(completed));
            steps.add(new PlanStep(required(values, prefix + "id"), details));
        }
        return steps;
    }

    private static void validateReferences(List<Assignment> assignments, List<PlanStep> steps) {
        Set<String> assignmentIds = new HashSet<>();
        for (Assignment assignment : assignments) {
            if (!assignmentIds.add(assignment.id())) throw new IllegalArgumentException("Duplicate assignment ID.");
        }
        Set<String> stepIds = new HashSet<>();
        for (PlanStep step : steps) {
            if (!stepIds.add(step.id()) || !assignmentIds.contains(step.assignmentId())) {
                throw new IllegalArgumentException("Invalid study-step reference or duplicate ID.");
            }
        }
    }

    @Override public void save(Planner planner) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Properties values = new Properties();
        writeAssignments(values, planner.assignments());
        writeSteps(values, planner.steps());
        replaceFile(values, parent);
    }

    private static void writeAssignments(Properties values, List<Assignment> assignments) {
        values.setProperty("assignments.count", Integer.toString(assignments.size()));
        for (int index = 0; index < assignments.size(); index++) {
            Assignment assignment = assignments.get(index);
            String prefix = "assignment." + index + ".";
            values.setProperty(prefix + "id", assignment.id());
            values.setProperty(prefix + "course", assignment.course());
            values.setProperty(prefix + "title", assignment.title());
            values.setProperty(prefix + "due", assignment.dueDate() == null ? "" : assignment.dueDate().toString());
            values.setProperty(prefix + "points", assignment.displayPoints());
            values.setProperty(prefix + "source", assignment.source().name());
        }
    }

    private static void writeSteps(Properties values, List<PlanStep> steps) {
        values.setProperty("steps.count", Integer.toString(steps.size()));
        for (int index = 0; index < steps.size(); index++) {
            PlanStep step = steps.get(index);
            String prefix = "step." + index + ".";
            values.setProperty(prefix + "id", step.id());
            values.setProperty(prefix + "assignmentId", step.assignmentId());
            values.setProperty(prefix + "text", step.text());
            values.setProperty(prefix + "completed", Boolean.toString(step.completed()));
        }
    }

    private void replaceFile(Properties values, Path parent) throws IOException {
        Path temporary = Files.createTempFile(parent, "assignments-", ".xml.tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                values.storeToXML(output, "Course Compass assignments and plan steps", "UTF-8");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unavailable) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }

    @Override public void backup(Planner planner) throws IOException {
        new AssignmentStore(file.resolveSibling("assignments-before-cleanup.xml")).save(planner);
    }

    private static String required(Properties values, String key) {
        String value = values.getProperty(key);
        if (value == null) throw new IllegalArgumentException("Missing property: " + key);
        return value;
    }

    private static int count(Properties values, String key) {
        int count = Integer.parseInt(required(values, key));
        if (count < 0) throw new IllegalArgumentException("Negative record count.");
        return count;
    }
}
