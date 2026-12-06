package com.talentmatch.common.exception;

/** 404: the resource does not exist or is outside the caller's scope. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}