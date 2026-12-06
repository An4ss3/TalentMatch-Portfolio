package com.talentmatch.common.exception;

/** 401: authentication failed (bad credentials, deactivated account). */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}