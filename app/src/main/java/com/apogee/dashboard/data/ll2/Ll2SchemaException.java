package com.apogee.dashboard.data.ll2;

/**
 * Raised when an upstream LL2 payload is malformed JSON, missing required envelope fields,
 * or contains non-empty results where every record is invalid.
 */
public final class Ll2SchemaException extends Exception {
    public Ll2SchemaException(String message) {
        super(message);
    }

    public Ll2SchemaException(String message, Throwable cause) {
        super(message, cause);
    }
}
