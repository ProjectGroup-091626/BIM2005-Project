package com.example.library.cli;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import com.example.library.repo.SafeFile;
import com.example.library.service.LibraryException;
import com.example.library.service.LibraryService;
import com.example.library.service.Report;
import java.io.IOException;
import java.nio.file.Path;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * PURPOSE: All commands the user can type. Each command is a method annotated with @Command;
 * Shell finds them via reflection. Methods only read input, call LibraryService, and return
 * text for the user (NO business rules here).
 */
public final class LibraryCommands { // container for command methods
    private final LibraryService service;

    public LibraryCommands(LibraryService service) { // constructor
        this.service = service;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean contains(String text, String part) { // case-insensitive "contains"
        return text.toLowerCase(java.util.Locale.ROOT).contains(part.toLowerCase(java.util.Locale.ROOT)); // Locale.ROOT: avoid Turkish I/i issue
    }

    private <T> String lines(List<T> items, Function<T, String> describe, String emptyMessage) { // converts list to lines
        if (items.isEmpty()) {
            return emptyMessage;
        }
        return items.stream().map(describe).collect(Collectors.joining("\n")); // one line per item
    }

    private String describe(Book b, Set<Integer> onLoan) {
        String status = onLoan.contains(b.id()) ? " [ON LOAN]" : ""; // HashSet.contains: is book currently on loan? (O(1))
        return "[" + b.id() + "] " + b.title() + " by " + b.author() + " (" + b.year() + ")" + status; // e.g. [12] Java for Beginners by Jane Doe (2024)
    }

    private String describe(Member m) {
        return "[" + m.id() + "] " + m.name() + " <" + m.email() + ">, " + m.city(); // e.g. [3] Alice Smith <a@x.com>, Antalya
    }

    private String describe(Loan l) {
        String status;
        if (!l.isActive()) { // returned
            status = "returned on " + l.returnDate();
        } else if (l.dueDate().isBefore(service.today())) { // overdue
            status = "OVERDUE since " + l.dueDate();
        } else { // normal active loan
            status = "due " + l.dueDate();
        }
        return "Loan " + l.id() + ": book " + l.bookId() + ", member " + l.memberId() + ", loaned " + l.loanDate() + ", " + status;
    }

    // ------------------------------------------------------------------ BOOK (CRUD + search)

    @Command(name = "book add", description = "Add a new book", usage = "book add --title \"Java for Beginners\" --author \"Jane Doe\" --year 2024")
    public String bookAdd(Args a) {
        Book book = service.addBook(a.required("title"), a.required("author"), a.requiredInt("year")); // read required options and add
        return "Book " + book.id() + " added.";
    }

    @Command(name = "book list", description = "List books; filter by title, author, year or status", usage = "book list [--title T] [--author A] [--year Y] [--status available|onloan]")
    public String bookList(Args a) { // READ + filter (search on at least 2 fields)
        Predicate<Book> filter = b -> true; // initial pass-all filter
        if (a.get("title").isPresent()) { // if title given
            String t = a.required("title");
            filter = filter.and(b -> contains(b.title(), t)); // chain predicate (Predicate.and)
        }
        if (a.get("author").isPresent()) { // if author given
            String au = a.required("author");
            filter = filter.and(b -> contains(b.author(), au)); // add condition
        }
        if (a.getInt("year").isPresent()) { // if year given
            int y = a.requiredInt("year");
            filter = filter.and(b -> b.year() == y); // add condition
        }
        Set<Integer> onLoan = service.bookIdsOnLoan(); // set of books on loan (computed once)
        if (a.get("status").isPresent()) { // if status given (4th filter field)
            String status = a.required("status");
            filter = switch (status) {
                case "available" -> filter.and(b -> !onLoan.contains(b.id())); // on shelf
                case "onloan" -> filter.and(b -> onLoan.contains(b.id())); // on loan
                default -> throw new LibraryException("Status must be available or onloan.");
            };
        }
        return lines(service.findBooks(filter), b -> describe(b, onLoan), "No books found.");
    }

    @Command(name = "book find", description = "Show one book by id", usage = "book find --id 12")
    public String bookFind(Args a) { // READ (single record)
        return describe(service.getBook(a.requiredInt("id")), service.bookIdsOnLoan()); // service throws "not found" if missing
    }

    @Command(name = "book update", description = "Change the title, author or year of a book", usage = "book update --id 12 [--title T] [--author A] [--year Y]")
    public String bookUpdate(Args a) {
        Book old = service.getBook(a.requiredInt("id")); // existing record
        Book updated = new Book(old.id(), // id unchanged
                a.get("title").orElse(old.title()), // keep old if omitted
                a.get("author").orElse(old.author()),
                a.getInt("year").orElse(old.year()));
        service.updateBook(updated); // validate and save
        return "Book " + old.id() + " updated.";
    }

    @Command(name = "book delete", description = "Delete a book (not allowed while on loan)", usage = "book delete --id 12")
    public String bookDelete(Args a) {
        int id = a.requiredInt("id");
        service.deleteBook(id); // rules checked in service
        return "Book " + id + " deleted.";
    }

    // ------------------------------------------------------------------ MEMBER (CRUD + search)

    @Command(name = "member add", description = "Add a new member", usage = "member add --name \"Alice Smith\" --email alice@example.com [--city Antalya]")
    public String memberAdd(Args a) {
        Member member = service.addMember(a.required("name"), a.required("email"), a.get("city").orElse("Unknown")); // default city "Unknown"
        return "Member " + member.id() + " added.";
    }

    @Command(name = "member list", description = "List members; filter by name or city", usage = "member list [--name N] [--city C]")
    public String memberList(Args a) {
        Predicate<Member> filter = m -> true; // initial filter
        if (a.get("name").isPresent()) { // if name given
            String n = a.required("name");
            filter = filter.and(m -> contains(m.name(), n)); // add condition
        }
        if (a.get("city").isPresent()) { // if city given
            String c = a.required("city");
            filter = filter.and(m -> contains(m.city(), c)); // add condition
        }
        return lines(service.findMembers(filter), this::describe, "No members found.");
    }

    @Command(name = "member find", description = "Show one member by id", usage = "member find --id 3")
    public String memberFind(Args a) { // READ (single record)
        return describe(service.getMember(a.requiredInt("id"))); // error if missing
    }

    @Command(name = "member update", description = "Change name, email or city of a member", usage = "member update --id 3 [--name N] [--email E] [--city C]")
    public String memberUpdate(Args a) {
        Member old = service.getMember(a.requiredInt("id")); // existing record
        Member updated = new Member(old.id(), a.get("name").orElse(old.name()), a.get("email").orElse(old.email()), a.get("city").orElse(old.city())); // keep omitted fields
        service.updateMember(updated); // validate and save
        return "Member " + old.id() + " updated.";
    }

    @Command(name = "member delete", description = "Delete a member (not allowed while books are on loan)", usage = "member delete --id 3")
    public String memberDelete(Args a) {
        int id = a.requiredInt("id");
        service.deleteMember(id); // rules in service
        return "Member " + id + " deleted.";
    }

    // ------------------------------------------------------------------ LOAN (core process)

    @Command(name = "loan borrow", description = "Borrow a book (max 3 per member, 14 days)", usage = "loan borrow --book 12 --member 3")
    public String loanBorrow(Args a) { // CORE PROCESS
        Loan loan = service.borrow(a.requiredInt("book"), a.requiredInt("member")); // business rules in service
        return "Loan " + loan.id() + " created. Due date: " + loan.dueDate(); // e.g. Loan 7 created. Due date: 2027-01-04
    }

    @Command(name = "loan return", description = "Return a borrowed book", usage = "loan return --loan 7")
    public String loanReturn(Args a) {
        Loan loan = service.returnBook(a.requiredInt("loan")); // return book
        StringBuilder text = new StringBuilder("Loan " + loan.id() + " returned.");
        long late = ChronoUnit.DAYS.between(loan.dueDate(), loan.returnDate()); // how many days late?
        if (late > 0) { // if late
            text.append(" It was ").append(late).append(" day(s) late."); // inform
        }
        service.nextInWaitingList(loan.bookId()).ifPresent(r -> // if someone is waiting (Optional.ifPresent)
                text.append("\nNext in waiting list for book ").append(r.bookId()).append(": member ").append(r.memberId()).append(".")); // notify
        return text.toString();
    }

    @Command(name = "loan list", description = "List loans; filter by member or status (active, returned, overdue)", usage = "loan list [--member 3] [--status overdue]")
    public String loanList(Args a) {
        Predicate<Loan> filter = l -> true;
        if (a.getInt("member").isPresent()) { // if member given
            int m = a.requiredInt("member");
            filter = filter.and(l -> l.memberId() == m); // add condition
        }
        if (a.get("status").isPresent()) {
            String status = a.required("status");
            filter = switch (status) { // select condition by status
                case "active" -> filter.and(Loan::isActive); // unreturned
                case "returned" -> filter.and(l -> !l.isActive()); // returned
                case "overdue" -> filter.and(l -> l.isActive() && l.dueDate().isBefore(service.today())); // past due date
                default -> throw new LibraryException("Status must be active, returned or overdue."); // invalid value
            };
        }
        return lines(service.findLoans(filter), this::describe, "No loans found.");
    }

    // ------------------------------------------------------------------ WAITING LIST

    @Command(name = "reserve add", description = "Join the waiting list of a book that is on loan", usage = "reserve add --book 12 --member 4")
    public String reserveAdd(Args a) {
        Reservation r = service.reserve(a.requiredInt("book"), a.requiredInt("member")); // rules in service
        return "Member " + r.memberId() + " added to the waiting list of book " + r.bookId() + ".";
    }

    @Command(name = "reserve list", description = "Show the waiting list of a book", usage = "reserve list --book 12")
    public String reserveList(Args a) { // show queue
        int bookId = a.requiredInt("book"); // book id
        List<Reservation> queue = List.copyOf(service.waitingQueue(bookId)); // convert Deque to list (preserving order)
        if (queue.isEmpty()) { // nobody waiting
            return "Nobody is waiting for book " + bookId + ".";
        }
        StringBuilder text = new StringBuilder("Waiting list for book " + bookId + ":");
        int position = 1;
        for (Reservation r : queue) { // in order
            text.append("\n  ").append(position++).append(". member ").append(r.memberId()).append(" (since ").append(r.createdOn()).append(")");
        }
        return text.toString();
    }

    // ------------------------------------------------------------------ REPORTS

    private static int positiveLimit(Args a) {
        int limit = a.getInt("limit").orElse(5);
        if (limit < 1) {
            throw new LibraryException("Option --limit must be at least 1.");
        }
        return limit;
    }

    private Report reportByName(String name, Args a) { // builds report by name
        return switch (name) {
            case "overdue" -> service.overdueReport(); // overdue loans
            case "most-borrowed" -> service.mostBorrowedReport(positiveLimit(a)); // most popular books
            case "members-per-city" -> service.membersPerCityReport(); // members by city
            default -> throw new LibraryException("Unknown report '" + name + "'. Use overdue, most-borrowed or members-per-city.");
        };
    }

    @Command(name = "report overdue", description = "Report: overdue loans", usage = "report overdue")
    public String reportOverdue(Args a) { // report 1
        return service.overdueReport().render(); // render to screen
    }

    @Command(name = "report most-borrowed", description = "Report: most borrowed books", usage = "report most-borrowed [--limit 5]")
    public String reportMostBorrowed(Args a) { // report 2
        return reportByName("most-borrowed", a).render(); // read limit and render
    }

    @Command(name = "report members-per-city", description = "Report: number of members in each city", usage = "report members-per-city")
    public String reportMembersPerCity(Args a) { // report 3
        return service.membersPerCityReport().render();
    }

    @Command(name = "report export", description = "Export a report as a CSV file", usage = "report export --name overdue --file overdue.csv")
    public String reportExport(Args a) { // export to CSV
        Report report = reportByName(a.required("name"), a); // build report
        Path file = Path.of(a.required("file")); // target file
        try {
            SafeFile.write(file, report.toCsvLines()); // temp file + ATOMIC_MOVE safe write
        } catch (IOException e) {
            throw new LibraryException("Cannot write " + file + ": " + e.getMessage());
        }
        return "Report exported to " + file + ".";
    }
}