package edu.bsu.coursecompass.data;

import edu.bsu.coursecompass.model.Planner;
import java.io.IOException;

public interface PlannerRepository {
    Planner load() throws IOException;
    void save(Planner planner) throws IOException;
    void backup(Planner planner) throws IOException;
}
