package com.example.library.model;

import com.example.library.validation.NotBlank;
import com.example.library.validation.Range;

/**models a book in Library Management System */
public record Book( // using record makes a Book immutable makes it a safe map key
        int id, // uniques identifier for the book, generated via IdGenerator
        @NotBlank String title, // Ensures the book title is not null, empty, or whitespace-only.
        @NotBlank String author, // Ensures the author name is not blank.
        @Range(min = 1000, max = 2100) int year // Ensures the publication year falls within a reasonable range
) { /**there is no isAvailable which is handled in LibraryService.java. */
     }
