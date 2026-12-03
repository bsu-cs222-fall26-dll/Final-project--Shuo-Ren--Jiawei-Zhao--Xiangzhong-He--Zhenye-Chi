package edu.bsu.coursecompass;

import org.junit.jupiter.api.Test;
import java.lang.reflect.Modifier;
import static org.junit.jupiter.api.Assertions.*;

/** Packaging checks without starting the GUI or accessing personal saved data. */
class StartupConfigurationTest {
    @Test void configuredEntryPointAndApplicationCanBeLoaded() throws ReflectiveOperationException {
        String entry = System.getProperty("coursecompass.mainClass", "edu.bsu.coursecompass.Launcher");
        Class.forName("edu.bsu.coursecompass.CourseCompassApp", false, getClass().getClassLoader());
        var main = Class.forName(entry).getMethod("main", String[].class);
        assertTrue(Modifier.isStatic(main.getModifiers()) && main.getReturnType() == void.class);
    }

    @Test void stylesheetIsOnTheRuntimeClasspath() {
        assertNotNull(getClass().getResource("/course-compass.css"));
    }
}
