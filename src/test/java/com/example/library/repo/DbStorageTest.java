package com.example.library.repo; // test edilen sınıfla aynı paket

import static org.junit.jupiter.api.Assertions.assertEquals; // eşitlik denetimi
import static org.junit.jupiter.api.Assertions.assertThrows; // beklenen hata
import static org.junit.jupiter.api.Assertions.assertTrue; // doğruluk denetimi

import com.example.library.TestSupport; // sabit saat
import com.example.library.model.Book; // test verisi
import com.example.library.model.Loan; // test verisi
import com.example.library.service.LibraryException; // beklenen hata
import com.example.library.service.LibraryService; // iş mantığı
import org.junit.jupiter.api.Test; // test işaretleyici

/** AMAÇ (Bonus): Veritabanı sürümünün dosya sürümüyle aynı sözleşmeyi uyguladığını ve rollback'in çalıştığını kanıtlamak. */
class DbStorageTest { // testler (H2 bellek içi veritabanı kullanır)

    private DbStorage newDb() { // her test kendi boş veritabanını açar
        return new DbStorage("jdbc:h2:mem:test" + System.nanoTime()); // benzersiz ad: testler karışmaz
    }

    @Test // başarılı durum
    void saveFindAndDeleteWork() { // Repository sözleşmesi
        try (DbStorage db = newDb()) { // kapanınca bağlantı kapanır
            db.books().save(new Book(1, "Java", "Jane", 2024)); // ekle
            assertEquals("Java", db.books().findById(1).orElseThrow().title()); // bul
            db.books().save(new Book(1, "Java 2", "Jane", 2025)); // aynı id = güncelle
            assertEquals(1, db.books().findAll().size()); // hâlâ tek kayıt
            assertTrue(db.books().deleteById(1)); // sil
            assertTrue(db.books().findById(1).isEmpty()); // artık yok
        }
    }

    @Test // başarılı durum
    void nullReturnDateIsStoredAndRead() { // SQL NULL <-> Java null
        try (DbStorage db = newDb()) { // veritabanı
            db.loans().save(new Loan(1, 1, 1, java.time.LocalDate.parse("2027-01-01"), java.time.LocalDate.parse("2027-01-15"), null)); // iade yok
            assertTrue(db.loans().findById(1).orElseThrow().isActive()); // aktif olarak geri okundu
        }
    }

    @Test // başarısızlık durumu: ROLLBACK
    void transactionIsRolledBackOnError() { // hata olursa yazılanlar geri alınır
        try (DbStorage db = newDb()) { // veritabanı
            assertThrows(IllegalStateException.class, () -> db.runInTransaction(() -> { // transaction içinde
                db.books().save(new Book(1, "Ghost", "Nobody", 2020)); // önce yaz
                throw new IllegalStateException("boom"); // sonra hata
            }));
            assertTrue(db.books().findAll().isEmpty()); // yazılan geri alındı
        }
    }

    @Test // uçtan uca
    void borrowAndReturnWorkOnTheDatabase() { // aynı iş kuralları veritabanında da çalışır
        try (DbStorage db = newDb()) { // veritabanı
            LibraryService service = new LibraryService(db, TestSupport.clockAt("2027-01-01")); // aynı servis, farklı depolama
            int book = service.addBook("A", "B", 2020).id(); // kitap
            int alice = service.addMember("Alice", "alice@example.com", "Antalya").id(); // üye
            Loan loan = service.borrow(book, alice); // ödünç ver
            assertThrows(LibraryException.class, () -> service.borrow(book, alice)); // aynı kitap tekrar verilemez
            service.returnBook(loan.id()); // iade
            assertTrue(service.activeLoanOf(book).isEmpty()); // kitap serbest
        }
    }
}