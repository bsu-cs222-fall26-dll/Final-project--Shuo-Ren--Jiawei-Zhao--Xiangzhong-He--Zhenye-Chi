package edu.bsu.coursecompass.model;

import java.util.List;
import java.util.Locale;

public final class AssignmentSearch {
    private AssignmentSearch() { }
    public record Query(String course, String title) {
        public Query {
            course = normalize(course);
            title = normalize(title);
        }
    }
    public static List<Assignment> matching(List<Assignment> assignments, Query query) {
        return assignments.stream().filter(item -> normalize(item.course()).contains(query.course())
                && normalize(item.title()).contains(query.title())).toList();
    }
    private static String normalize(String text) {
        return text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
    }
}