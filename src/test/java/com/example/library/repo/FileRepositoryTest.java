package com.example.library.repo; // test edilen sınıfla aynı paket

import static org.junit.jupiter.api.Assertions.assertEquals; // eşitlik denetimi
import static org.junit.jupiter.api.Assertions.assertFalse; // yanlışlık denetimi
import static org.junit.jupiter.api.Assertions.assertTrue; // doğruluk denetimi

import com.example.library.TestSupport; // geçici klasör yardımcısı
import com.example.library.model.Book; // test verisi
import java.io.IOException; // dosya hatası
import java.nio.file.Files; // dosya işlemleri
import java.nio.file.Path; // dosya yolu
import java.util.ArrayList; // uyarı listesi
import java.util.List; // liste arayüzü
import java.util.stream.Stream; // klasör listeleme
import org.junit.jupiter.api.Test; // test işaretleyici

/** AMAÇ (Hafta 5 + 12): Dosyaya yazılan verinin yeniden açılışta geri geldiğini ve bozuk satırın programı çökertmediğini kanıtlamak. */
class FileRepositoryTest { // testler

    private FileRepository<Book, Integer> open(Path dir, List<String> warnings) { // aynı dosyayı açan yardımcı
        return new FileRepository<>(dir.resolve("books.csv"), Codecs.BOOKS, Book::id, warnings::add); // uyarılar listeye gider
    }

    @Test // başarılı durum
    void savedBooksComeBackAfterRestart() { // kalıcılık
        Path dir = TestSupport.tempDir(); // temiz klasör
        FileRepository<Book, Integer> first = open(dir, new ArrayList<>()); // ilk "program çalışması"
        first.save(new Book(1, "Java, 3rd Edition", "Jane", 2024)); // virgüllü başlık
        first.flush(); // diske yaz
        FileRepository<Book, Integer> second = open(dir, new ArrayList<>()); // ikinci "program çalışması"
        assertEquals("Java, 3rd Edition", second.findById(1).orElseThrow().title()); // veri geri geldi
    }

    @Test // başarılı durum
    void deleteIsPersisted() { // silme de kalıcı olmalı
        Path dir = TestSupport.tempDir(); // temiz klasör
        FileRepository<Book, Integer> repo = open(dir, new ArrayList<>()); // depo
        repo.save(new Book(1, "A", "X", 2000)); // kayıt ekle
        repo.flush(); // yaz
        assertTrue(repo.deleteById(1)); // sil
        repo.flush(); // tekrar yaz
        assertTrue(open(dir, new ArrayList<>()).findAll().isEmpty()); // yeniden açınca boş
    }

    @Test // başarısızlık durumu
    void badLineIsSkippedWithWarning() throws IOException { // bozuk satır programı çökertmemeli
        Path dir = TestSupport.tempDir(); // temiz klasör
        Files.writeString(dir.resolve("books.csv"), "id,title,author,year\n1,Good,Jane,2020\nabc,Broken,Bob,2021\n"); // ikinci satır bozuk
        List<String> warnings = new ArrayList<>(); // uyarıları topla
        FileRepository<Book, Integer> repo = open(dir, warnings); // dosyayı oku
        assertEquals(1, repo.findAll().size()); // sağlam satır yüklendi
        assertEquals(1, warnings.size()); // bozuk satır için bir uyarı
    }

    @Test // başarılı durum
    void flushLeavesNoTemporaryFiles() throws IOException { // güvenli kaydetme çöp bırakmamalı
        Path dir = TestSupport.tempDir(); // temiz klasör
        FileRepository<Book, Integer> repo = open(dir, new ArrayList<>()); // depo
        repo.save(new Book(1, "A", "X", 2000)); // kayıt
        repo.flush(); // yaz
        try (Stream<Path> files = Files.list(dir)) { // klasörü listele (Stream kapatılmalı)
            assertFalse(files.anyMatch(p -> p.toString().endsWith(".tmp"))); // geçici dosya kalmamalı
        }
    }
}