package com.example.library.validation;

import com.example.library.service.LibraryException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

//@NotBlank and @Range only describe the rules, while Validator actually reads and enforces them at runtime using Java reflection
public final class Validator { // It is a utility class with only static methods. Making the class final prevents inheritance
    private Validator() { }

    //Takes any object and returns a List<String> of error messages (an empty list means the object is valid)
    public static List<String> validate(Object target) {
        List<String> errors = new ArrayList<>();
        RecordComponent[] components = target.getClass().getRecordComponents();
        if (components == null) {
            return errors;
        }
        for (RecordComponent rc : components) {
            Object value = read(rc, target); // Reads its current value
            NotBlank notBlank = rc.getAnnotation(NotBlank.class);
            if (notBlank != null && (value == null || value.toString().isBlank())) { //if annotation is present and the value is null or blank
                errors.add(rc.getName() + ": " + notBlank.message()); //add to the list
            }
            Range range = rc.getAnnotation(Range.class);
            if (range != null && value instanceof Number number) {
                long n = number.longValue();
                if (n < range.min() || n > range.max()) {
                    errors.add(rc.getName() + ": " + n + " is not between " + range.min() + " and " + range.max());
                }
            }
        }
        return errors;
    }

    //throws a single LibraryException ("Invalid data: ...") so the user sees a clean, readable message instead of a crash.
    public static void check(Object target) {
        List<String> errors = validate(target);
        if (!errors.isEmpty()) {
            throw new LibraryException("Invalid data: " + String.join("; ", errors));
        }
    }

    private static Object read(RecordComponent rc, Object target) {
        try {
            return rc.getAccessor().invoke(target);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Cannot read " + rc.getName(), e);//it's an unexpected bug—so the method wraps the original error e in an unchecked IllegalStateException with a clear message
        }
    }
}
