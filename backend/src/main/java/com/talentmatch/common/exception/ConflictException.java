package com.talentmatch.common.exception;

/** 409: a business rule or the current state forbids the operation. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}