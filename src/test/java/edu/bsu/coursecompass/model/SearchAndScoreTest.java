package edu.bsu.coursecompass.model;
import edu.bsu.coursecompass.Fixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SearchAndScoreTest {
    private final List<Assignment> items=List.of(Fixtures.canvas("1", "Essay [Lab]"), Fixtures.canvas("2", "Reading"));
    @Test void searchesCaseInsensitively() {
        assertEquals(1, AssignmentSearch.matching(items, new AssignmentSearch.Query("cs222", "ESSAY")).size());
    }
    @Test void combinesBothFilters() {
        assertTrue(AssignmentSearch.matching(items, new AssignmentSearch.Query("Math", "Essay")).isEmpty());
    }
    @Test void treatsBracketsLiterally() {
        assertEquals(1, AssignmentSearch.matching(items, new AssignmentSearch.Query("", "[Lab]")).size());
    }
    @Test void clearingFiltersRestoresEverything() {
        assertEquals(2, AssignmentSearch.matching(items, new AssignmentSearch.Query("", "")).size());
    }
    @Test void unmatchedSearchHasNoResults() {
        assertTrue(AssignmentSearch.matching(items, new AssignmentSearch.Query("", "missing")).isEmpty());
    }
    @ParameterizedTest @CsvSource({"85,100,85.00", "7.5,10,75.00", "1,3,33.33", "0,10,0.00", "11,10,110.00"})
    void calculatesAssignmentPercentage(String earned, String possible, String expected) {
        assertEquals(new BigDecimal(expected), WhatIfScoreCalculator.percentage(new BigDecimal(earned), new BigDecimal(possible)));
    }
    @Test void rejectsNegativeScore() {
        assertThrows(IllegalArgumentException.class, () -> WhatIfScoreCalculator.percentage(new BigDecimal("-1"), BigDecimal.TEN));
    }
    @Test void rejectsZeroMaximum() {
        assertThrows(IllegalArgumentException.class, () -> WhatIfScoreCalculator.percentage(BigDecimal.ONE, BigDecimal.ZERO));
    }
}