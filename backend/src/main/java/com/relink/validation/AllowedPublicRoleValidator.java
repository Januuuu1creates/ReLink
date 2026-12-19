package com.relink.validation;

import com.relink.model.UserRole;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.EnumSet;
import java.util.Set;

/**
 * Validator ensuring only non-privileged roles are accepted during public registration.
 */
public class AllowedPublicRoleValidator implements ConstraintValidator<AllowedPublicRole, UserRole> {

    private static final Set<UserRole> PUBLIC_ROLES = EnumSet.of(
            UserRole.DONOR,
            UserRole.NGO,
            UserRole.VOLUNTEER
    );

    @Override
    public boolean isValid(UserRole value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // @NotNull handles null checks
        }
        return PUBLIC_ROLES.contains(value);
    }
}
