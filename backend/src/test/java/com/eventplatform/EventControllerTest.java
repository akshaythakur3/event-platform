package com.eventplatform;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EventControllerTest {
    @Test
    void csvEscapesCellsAndPreventsSpreadsheetFormulas() {
        assertEquals("\"'=1+1\"", EventController.csv("=1+1"));
        assertEquals("\"'\t@SUM(A1)\"", EventController.csv("\t@SUM(A1)"));
        assertEquals("\"a\"\"b\"", EventController.csv("a\"b"));
        assertEquals("\"\"", EventController.csv(null));
    }
}
