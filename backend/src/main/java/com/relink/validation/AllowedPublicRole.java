package com.relink.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that a user role is permitted for public self-registration
 * (DONOR, NGO, or VOLUNTEER; excludes ADMIN).
 */
@Documented
@Constraint(validatedBy = AllowedPublicRoleValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedPublicRole {

    String message() default "Public registration only allows DONOR, NGO, or VOLUNTEER roles";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
