package com.example.library.service;

import static org.junit.jupiter.api.Assertions.*;
import com.example.library.TestSupport;
import com.example.library.model.Loan;
import com.example.library.repo.FileStorage;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LibraryServiceTest {
    private Path dir;
    private FileStorage storage;
    private LibraryService service;

    @BeforeEach // fresh environment per test
    void setUp() {
        dir = TestSupport.tempDir();
        storage = new FileStorage(dir, warning -> { }); //do nothing with those runtime messages during this unit test
        service = new LibraryService(storage, TestSupport.clockAt("2027-01-01")); //fixed date
    }

    private int book(String title) {
        return service.addBook(title, "Author", 2020).id();
    }

    private int member(String name) {
        return service.addMember(name, name.toLowerCase() + "@example.com", "Antalya").id();
    }

    @Test //rule 2 : 14 days
    void borrowSetsDueDateFourteenDaysLater() {
        Loan loan = service.borrow(book("A"), member("Alice"));
        assertEquals(LocalDate.parse("2027-01-15"), loan.dueDate()); //01.01.2027 + 14 days = 15.01.2027
    }

    @Test //rule 1 : max 3 books
    void fourthBookIsRejected() {
        int alice = member("Alice");
        for (int i = 0; i < 3; i++) {
            service.borrow(book("Book" + i), alice);
        }
        LibraryException e = assertThrows(LibraryException.class, () -> service.borrow(book("Book4"), alice));
        assertTrue(e.getMessage().contains("maximum"));
    }

    @Test //rule 3
    void bookAlreadyOnLoanIsRejected() {
        int b = book("A");
        service.borrow(b, member("Alice")); //Alice wants this book and takes it
        int bob = member("Bob"); //Bob also wants this book
        assertThrows(LibraryException.class, () -> service.borrow(b, bob)); //rejection
    }

    @Test //rule 3
    void bookOnLoanCannotBeDeleted() {
        int b = book("A");
        service.borrow(b, member("Alice"));
        assertThrows(LibraryException.class, () -> service.deleteBook(b)); //rejection
        assertTrue(service.findBook(b).isPresent()); //verifies the book is still there
    }

    @Test
    void returnedBookCanBeBorrowedAgain() { //after Alice returns a book, Bob can borrow it, and there are now 2 total loan records
        int b = book("A");
        Loan loan = service.borrow(b, member("Alice"));
        service.returnBook(loan.id());
        service.borrow(b, member("Bob"));
        assertEquals(2, service.findLoans(l -> true).size());
    }

    @Test
    void returningTwiceIsRejected() { // one returning on the same loan
        Loan loan = service.borrow(book("A"), member("Alice"));
        service.returnBook(loan.id());
        assertThrows(LibraryException.class, () -> service.returnBook(loan.id()));
    }

    @Test //rule 4
    void waitingListGivesPriorityToTheFirstMember() {
        int b = book("A");
        Loan loan = service.borrow(b, member("Alice"));  //Alice takes the book
        int bob = member("Bob");
        int cem = member("Cem");
        service.reserve(b, bob); //Bob in queue
        service.reserve(b, cem); //Cem in queue
        service.returnBook(loan.id()); // Alice returns the book
        assertThrows(LibraryException.class, () -> service.borrow(b, cem));
        service.borrow(b, bob); // First In First Out Logic
        assertEquals(cem, service.nextInWaitingList(b).orElseThrow().memberId());
    }

    @Test
    void reservingAnAvailableBookIsRejected() { // when book is available there is no need to wait in a queue
        int b = book("A");
        int alice = member("Alice");
        assertThrows(LibraryException.class, () -> service.reserve(b, alice));
    }

    @Test
    void unknownBookOrMemberIsRejected() {
        int alice = member("Alice");
        assertThrows(LibraryException.class, () -> service.borrow(99, alice));
        int b = book("A");
        assertThrows(LibraryException.class, () -> service.borrow(b, 99));
    }

    @Test
    void memberWithActiveLoanCannotBeDeleted() {
        int alice = member("Alice");
        service.borrow(book("A"), alice);
        assertThrows(LibraryException.class, () -> service.deleteMember(alice));
    }

    @Test
    void duplicateAndInvalidEmailsAreRejected() {
        service.addMember("Alice", "alice@example.com", "Antalya");
        assertThrows(LibraryException.class, () -> service.addMember("Alice2", "ALICE@example.com", "Izmir")); // same email because of equalsIgnoreCase
        assertThrows(LibraryException.class, () -> service.addMember("Bob", "no-at-sign", "Izmir"));
    }

    @Test
    void booksCanBeFilteredByTwoFields() {
        service.addBook("Java Basics", "Jane", 2020);
        service.addBook("Java Advanced", "Bob", 2024);
        assertEquals(2, service.findBooks(b -> b.title().contains("Java")).size());
        assertEquals(1, service.findBooks(b -> b.year() == 2024).size());
    }

    @Test
    void bookIdsOnLoanContainsOnlyActiveLoans() { //HashSet only tracks unreturned loans
        int a = book("A");
        int b = book("B");
        Loan loan = service.borrow(a, member("Alice"));
        assertTrue(service.bookIdsOnLoan().contains(a) && !service.bookIdsOnLoan().contains(b));
        service.returnBook(loan.id());
        assertTrue(service.bookIdsOnLoan().isEmpty());
    }

    @Test //Report 1
    void overdueReportListsOnlyLateLoans() {
        Loan late = service.borrow(book("A"), member("Alice"));
        LibraryService later = new LibraryService(storage, TestSupport.clockAt("2027-01-20"));
        assertTrue(service.overdueReport().rows().isEmpty());
        assertEquals(1, later.overdueReport().rows().size());
        assertEquals("5", later.overdueReport().rows().get(0).get(4));
        later.returnBook(late.id());
        assertTrue(later.overdueReport().rows().isEmpty());
    }

    @Test //Report 2
    void mostBorrowedReportCountsAllLoans() {
        int popular = book("Popular");
        int rare = book("Rare");
        int alice = member("Alice");
        service.returnBook(service.borrow(popular, alice).id());
        service.returnBook(service.borrow(popular, alice).id());
        service.borrow(rare, alice);
        assertEquals("Popular", service.mostBorrowedReport(5).rows().get(0).get(0));
        assertEquals("2", service.mostBorrowedReport(5).rows().get(0).get(1));
    }

    @Test //Report 3
    void membersPerCityReportGroupsAndSorts() {
        service.addMember("A", "a@x.com", "Izmir");
        service.addMember("B", "b@x.com", "Antalya");
        service.addMember("C", "c@x.com", "Antalya");
        var rows = service.membersPerCityReport().rows();
        assertEquals("Antalya", rows.get(0).get(0)); //alphabetically
        assertEquals("2", rows.get(0).get(1)); //two member with same city(Antalya)
        assertFalse(rows.isEmpty());
    }

    @Test
    void dataAndIdsSurviveARestart() { //restart case
        book("A");
        book("B");
        storage.flush(); //flushes two books to disk
        FileStorage reopened = new FileStorage(dir, warning -> { }); //creates a brand-new FileStorage pointing to the same dir
        LibraryService again = new LibraryService(reopened, TestSupport.clockAt("2027-01-01")); //creates a brand-new LibraryService
        assertEquals(2, again.findBooks(b -> true).size());
        assertEquals(3, again.addBook("C", "X", 2021).id());
    }
}
