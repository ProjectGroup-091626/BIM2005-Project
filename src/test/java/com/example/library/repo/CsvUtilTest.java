package com.example.library.repo; // test edilen sınıfla aynı paket

import static org.junit.jupiter.api.Assertions.assertEquals; // eşitlik denetimi
import static org.junit.jupiter.api.Assertions.assertThrows; // beklenen hata

import java.util.List; // liste arayüzü
import org.junit.jupiter.api.Test; // test işaretleyici

/** AMAÇ (Hafta 5): CSV'nin virgül ve tırnak içeren başlıklarla bozulmadığını kanıtlamak. */
class CsvUtilTest { // testler

    @Test // başarılı durum
    void simpleFieldsRoundTrip() { // basit alanlar
        List<String> fields = List.of("1", "Java", "Jane Doe"); // örnek satır
        assertEquals(fields, CsvUtil.parse(CsvUtil.format(fields))); // yaz sonra oku, aynısı gelmeli
    }

    @Test // başarılı durum
    void commasAndQuotesSurvive() { // virgül ve tırnak içeren alanlar
        List<String> fields = List.of("2", "Streams, \"Explained\"", "Bob"); // zor başlık
        assertEquals(fields, CsvUtil.parse(CsvUtil.format(fields))); // bozulmadan geri gelmeli
    }

    @Test // başarılı durum
    void newlineBecomesSpace() { // satır sonu dosya yapısını bozmasın
        assertEquals("a b", CsvUtil.format(List.of("a\nb"))); // satır sonu boşluğa dönüşür
    }

    @Test // başarısızlık durumu
    void unclosedQuoteFails() { // bozuk satır
        assertThrows(IllegalArgumentException.class, () -> CsvUtil.parse("1,\"abc")); // tırnak kapanmamış
    }
}