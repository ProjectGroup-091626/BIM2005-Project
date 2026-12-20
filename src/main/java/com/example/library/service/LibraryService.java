package com.example.library.service;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import com.example.library.repo.Storage;
import com.example.library.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

//the CLI calls LibraryService, and LibraryService calls the Storage interface
//without knowing whether the data is saved in CSV files or a database
public final class LibraryService {
    public static final int MAX_ACTIVE_LOANS = 3; // rule 1: max 3 books per each member
    public static final int LOAN_DAYS = 14;

    private final Storage storage;
    private final Clock clock; //Clock lets unit tests jump dates forward to test overdue loans reliably
    private final IdGenerator bookIds;
    private final IdGenerator memberIds;
    private final IdGenerator loanIds;
    private final IdGenerator reservationIds;

    public LibraryService(Storage storage, Clock clock) {
        this.storage = storage;
        this.clock = clock;
        List<Loan> allLoans = storage.loans().findAll();
        this.bookIds = new IdGenerator(Math.max(maxId(storage.books().findAll(), Book::id), maxId(allLoans, Loan::bookId)));
        this.memberIds = new IdGenerator(Math.max(maxId(storage.members().findAll(), Member::id), maxId(allLoans, Loan::memberId)));
        this.loanIds = IdGenerator.after(storage.loans().findAll(), Loan::id);
        this.reservationIds = IdGenerator.after(storage.reservations().findAll(), Reservation::id);
        //IDs continue right after the highest ID already stored in the files/database
    }

    private static <T> int maxId(List<T> items, java.util.function.ToIntFunction<T> idOf) {
        return items.stream().mapToInt(idOf).max().orElse(0);
    }

    public LocalDate today() {
        return LocalDate.now(clock); //instead of system time, use given time
    }

    // ------------------------------------------------------------------ BOOKS (CRUD)

    public Book addBook(String title, String author, int year) { // CREATE
        Validator.check(new Book(0, title.strip(), author.strip(), year)); // first verify so invalid input never wastes an ID
        return storage.books().save(new Book(bookIds.next(), title.strip(), author.strip(), year));
    }

    public Optional<Book> findBook(int id) { // READ
        return storage.books().findById(id);
    }

    public Book getBook(int id) {
        return findBook(id).orElseThrow(() -> new LibraryException("Book " + id + " not found."));
    }

    public List<Book> findBooks(Predicate<Book> filter) {
        return storage.books().findAll().stream().filter(filter).toList();
    }

    public Book updateBook(Book updated) { // UPDATE
        getBook(updated.id()); //makes sure the book actually exists first
        Validator.check(updated);
        return storage.books().save(updated); //saving a Book with the same id overwrites/updates the existing record
    }

    public void deleteBook(int id) { // DELETE
        storage.runInTransaction(() -> {
            getBook(id);
            if (activeLoanOf(id).isPresent()) { // rule 3: the book that is on loan cannot be deleted
                throw new LibraryException("Book " + id + " is on loan and cannot be deleted.");
            }
            storage.reservations().findAll().stream()
                    .filter(r -> r.bookId() == id)
                    .forEach(r -> storage.reservations().deleteById(r.id()));
            storage.books().deleteById(id);
        });
        //transaction: if anything fails halfway through, everything rolls back so the data never gets stuck in a half-updated state
    }

    // ------------------------------------------------------------------ MEMBERS (CRUD)

    public Member addMember(String name, String email, String city) { // CREATE
        Member candidate = new Member(0, name.strip(), email.strip(), city.strip());
        Validator.check(candidate);
        checkEmail(candidate.email(), 0);
        return storage.members().save(new Member(memberIds.next(), candidate.name(), candidate.email(), candidate.city()));
    }

    public Optional<Member> findMember(int id) { // READ
        return storage.members().findById(id);
    }

    public Member getMember(int id) {
        return findMember(id).orElseThrow(() -> new LibraryException("Member " + id + " not found."));
    }

    public List<Member> findMembers(Predicate<Member> filter) {
        return storage.members().findAll().stream().filter(filter).toList();
    }

    public Member updateMember(Member updated) { // UPDATE
        getMember(updated.id());
        Validator.check(updated);
        checkEmail(updated.email(), updated.id());
        return storage.members().save(updated);
    }

    public void deleteMember(int id) { // DELETE
        storage.runInTransaction(() -> {
            getMember(id);
            if (activeLoansOf(id).findAny().isPresent()) {
                throw new LibraryException("Member " + id + " still has books on loan and cannot be deleted.");
            }
            storage.reservations().findAll().stream()
                    .filter(r -> r.memberId() == id)
                    .forEach(r -> storage.reservations().deleteById(r.id()));
            storage.members().deleteById(id);
        });
    }

    private void checkEmail(String email, int ownId) {
        if (!email.contains("@")) { // ensures emails contain @
            throw new LibraryException("Invalid email: " + email);
        }
        boolean taken = storage.members().findAll().stream()
                .anyMatch(m -> m.id() != ownId && m.email().equalsIgnoreCase(email)); // is email used by another member
        if (taken) {
            throw new LibraryException("Email already used by another member: " + email);
        }
    }

    // ------------------------------------------------------------------ LOANS (core process)

    private java.util.stream.Stream<Loan> activeLoansOf(int memberId) {
        return storage.loans().findAll().stream()
                .filter(l -> l.memberId() == memberId && l.isActive());
    }

    public Optional<Loan> activeLoanOf(int bookId) {
        return storage.loans().findAll().stream()
                .filter(l -> l.bookId() == bookId && l.isActive())
                .findFirst();
    }

    public Set<Integer> bookIdsOnLoan() {
        return storage.loans().findAll().stream()
                .filter(Loan::isActive)
                .map(Loan::bookId)
                .collect(Collectors.toSet()); //HashSet: is this book on loan?
    }


    public Loan borrow(int bookId, int memberId) {
        return storage.inTransaction(() -> { // if an error occurs, everything in the database will be rolled back
            getBook(bookId);
            getMember(memberId);
            if (activeLoansOf(memberId).count() >= MAX_ACTIVE_LOANS) { //rule 1
                throw new LibraryException("Member " + memberId + " already has " + MAX_ACTIVE_LOANS + " books on loan (maximum).");
            }
            if (activeLoanOf(bookId).isPresent()) { //rule 3
                throw new LibraryException("Book " + bookId + " is already on loan. Use 'reserve add' to join the waiting list.");
            }
            Reservation head = nextInWaitingList(bookId).orElse(null); // rule 4
            if (head != null && head.memberId() != memberId) {
                throw new LibraryException("Book " + bookId + " is reserved for member " + head.memberId() + " (first in the waiting list).");
            }
            if (head != null) {
                storage.reservations().deleteById(head.id());
            }
            LocalDate today = today();
            Loan loan = new Loan(loanIds.next(), bookId, memberId, today, today.plusDays(LOAN_DAYS), null); //rule 2
            return storage.loans().save(loan);
        });
    }

    public Loan returnBook(int loanId) {
        return storage.inTransaction(() -> {
            Loan loan = storage.loans().findById(loanId)
                    .orElseThrow(() -> new LibraryException("Loan " + loanId + " not found."));
            if (!loan.isActive()) {
                throw new LibraryException("Loan " + loanId + " is already returned.");
            }
            return storage.loans().save(loan.markReturned(today()));
        });
    }

    public List<Loan> findLoans(Predicate<Loan> filter) {
        return storage.loans().findAll().stream().filter(filter).toList();
    }

    // ------------------------------------------------------------------ WAITING LIST

    public Deque<Reservation> waitingQueue(int bookId) {
        return storage.reservations().findAll().stream()
                .filter(r -> r.bookId() == bookId)
                .collect(Collectors.toCollection(ArrayDeque::new)); //First In First Out Logic
    }

    public Optional<Reservation> nextInWaitingList(int bookId) {
        return waitingQueue(bookId).stream()
                .filter(r -> activeLoansOf(r.memberId()).count() < MAX_ACTIVE_LOANS)
                .findFirst();
    }

    public Reservation reserve(int bookId, int memberId) {
        return storage.inTransaction(() -> {
            getBook(bookId);
            getMember(memberId);
            Optional<Loan> onLoan = activeLoanOf(bookId);
            Deque<Reservation> queue = waitingQueue(bookId);
            if (onLoan.isEmpty() && queue.isEmpty()) { //book is available
                throw new LibraryException("Book " + bookId + " is available. Borrow it directly instead of joining the waiting list.");
            }
            if (onLoan.isPresent() && onLoan.get().memberId() == memberId) { //member has this book
                throw new LibraryException("Member " + memberId + " already has this book.");
            }
            if (queue.stream().anyMatch(r -> r.memberId() == memberId)) {
                throw new LibraryException("Member " + memberId + " is already in the waiting list for book " + bookId + ".");
            }
            return storage.reservations().save(new Reservation(reservationIds.next(), bookId, memberId, today()));
        });
    }

    // ------------------------------------------------------------------ REPORTS (streams)

    private String titleOf(int bookId) {
        return findBook(bookId).map(Book::title).orElse("(deleted book " + bookId + ")");
    }

    private String nameOf(int memberId) {
        return findMember(memberId).map(Member::name).orElse("(deleted member " + memberId + ")");
    }

    //Report 1) Overdue Loans
    public Report overdueReport() {
        LocalDate today = today();
        List<List<String>> rows = storage.loans().findAll().stream()
                .filter(Loan::isActive)
                .filter(l -> l.dueDate().isBefore(today))
                .sorted(java.util.Comparator.comparing(Loan::dueDate))
                .map(l -> List.of(String.valueOf(l.id()), titleOf(l.bookId()), nameOf(l.memberId()),
                        l.dueDate().toString(), String.valueOf(ChronoUnit.DAYS.between(l.dueDate(), today)))) //calculates days overdue
                .toList();
        return new Report("Overdue loans", List.of("loan", "book", "member", "due date", "days overdue"), rows);
    }

    //Report 2) Most Borrowed Books
    public Report mostBorrowedReport(int limit) {
        Map<Integer, Long> counts = storage.loans().findAll().stream()
                .collect(Collectors.groupingBy(Loan::bookId, Collectors.counting()));
        List<List<String>> rows = counts.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed() // in descending order
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(e -> List.of(titleOf(e.getKey()), String.valueOf(e.getValue())))
                .toList();
        return new Report("Most borrowed books", List.of("book", "times borrowed"), rows);
    }

    //Report 3) Members per City
    public Report membersPerCityReport() {
        Map<String, Long> perCity = storage.members().findAll().stream()
                .collect(Collectors.groupingBy(Member::city, TreeMap::new, Collectors.counting())); // TreeMap:sorting alphabetically
        List<List<String>> rows = perCity.entrySet().stream()
                .map(e -> List.of(e.getKey(), String.valueOf(e.getValue())))
                .toList();
        return new Report("Members per city", List.of("city", "members"), rows);
    }
}