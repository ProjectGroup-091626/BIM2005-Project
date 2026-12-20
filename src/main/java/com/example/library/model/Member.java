package com.example.library.model;
import com.example.library.validation.NotBlank;

public record Member(
        int id,
        @NotBlank String name,
        @NotBlank String email, //@NotBlank checks that it isn't empty, checkEmail method in LibraryService.java
                                //controls whether the email contains "@" or not
        @NotBlank String city //support the "members per city" stream report, checks memberAdd method in LibraryCommands.java
                              // if not written -> Unknown

) { }
