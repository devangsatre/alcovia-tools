package com.alcovia.tools.dataset;

/**
 * Thrown when the read-only source datasets cannot be loaded or are internally inconsistent.
 *
 * <p>Loading is fail-fast on purpose: a missing or malformed dataset must stop the application
 * at startup instead of surfacing later as a confusing tool result.</p>
 */
public class DatasetLoadingException extends RuntimeException {

    public DatasetLoadingException(String message) {
        super(message);
    }

    public DatasetLoadingException(String message, Throwable cause) {
        super(message, cause);
    }
}
