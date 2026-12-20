package com.example.library; // testlerin ortak yardımcıları

import java.io.IOException; // dosya hatası
import java.nio.file.Files; // dosya işlemleri
import java.nio.file.Path; // dosya yolu
import java.time.Clock; // sabit saat
import java.time.Instant; // an
import java.time.LocalDate; // tarih
import java.time.ZoneOffset; // saat dilimi

/** AMAÇ: Testlerde tekrar eden iki işi tek yerde toplamak: geçici klasör ve sabit saat. */
public final class TestSupport { // yardımcı sınıf
    private TestSupport() { } // nesne yaratılmasın

    public static Path tempDir() { // her test kendi boş klasörünü kullansın (testler birbirini etkilemesin)
        try { // klasör oluşturma hata verebilir
            return Files.createTempDirectory("library-test"); // işletim sisteminin geçici klasöründe yeni klasör
        } catch (IOException e) { // oluşturulamadıysa
            throw new IllegalStateException(e); // test zaten başarısız olsun
        }
    }

    public static Clock clockAt(String isoDate) { // "bugün"ü sabitleyen saat (örn. "2027-01-01")
        return Clock.fixed(LocalDate.parse(isoDate).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC); // o günün başlangıcında donmuş saat
    }
}