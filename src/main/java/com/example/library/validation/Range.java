package com.example.library.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

//custom runtime annotation to constrain numeric values to an allowed range
@Retention(RetentionPolicy.RUNTIME) // Keeps the annotation available while the program is running
@Target(ElementType.RECORD_COMPONENT) // can be placed only on components inside a record declaration
public @interface Range {
    int min(); //has no default value so required whenever you use @Range
    int max(); //has no default value so required whenever you use @Range
}
