package com.ridehailing.exception;

/** Checked root of every business failure: the caller is forced to deal with it. */
public class RideHailingException extends Exception {
    public RideHailingException(String message) {
        super(message);
    }
}
