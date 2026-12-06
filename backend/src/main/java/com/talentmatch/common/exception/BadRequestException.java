package com.talentmatch.common.exception;

/** 400: the request is invalid beyond simple field validation. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}