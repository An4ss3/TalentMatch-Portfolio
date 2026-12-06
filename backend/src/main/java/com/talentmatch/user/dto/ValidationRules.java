package com.talentmatch.user.dto;

/** Shared validation constants for account DTOs. */
public final class ValidationRules {

    /** 8 to 72 characters (BCrypt limit) with at least one letter and one digit. */
    public static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    public static final String PASSWORD_MESSAGE = "Password must be 8 to 72 characters and contain a letter and a digit";
    public static final String PHONE_REGEX = "^[+0-9 ().-]{6,30}$";

    private ValidationRules() {
    }
}