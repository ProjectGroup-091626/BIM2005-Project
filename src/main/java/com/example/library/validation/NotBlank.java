package com.example.library.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME) //Java's reflection API can only read RUNTIME annotations
@Target(ElementType.RECORD_COMPONENT) //can be placed—only on components inside a record declaration
public @interface NotBlank { // @interface to define custom annotation
    String message() default "must not be blank";
}
