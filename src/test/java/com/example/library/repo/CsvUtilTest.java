package com.example.library.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.List; //
import org.junit.jupiter.api.Test;

class CsvUtilTest {

    @Test
    void simpleFieldsRoundTrip() {
        List<String> fields = List.of("1", "Java", "Jane Doe");
        assertEquals(fields, CsvUtil.parse(CsvUtil.format(fields)));
    }

    @Test
    void commasAndQuotesSurvive() {
        List<String> fields = List.of("2", "Streams, \"Explained\"", "Bob");
        assertEquals(fields, CsvUtil.parse(CsvUtil.format(fields)));
    }

    @Test
    void newlineBecomesSpace() {
        assertEquals("a b", CsvUtil.format(List.of("a\nb")));
    }

    @Test
    void unclosedQuoteFails() {
        assertThrows(IllegalArgumentException.class, () -> CsvUtil.parse("1,\"abc"));
    }
}