package com.apogee.dashboard.data.network;

import java.io.IOException;

/**
 * Injectable HTTPS transport boundary for LaunchRepository (strictly HTTPS in production,
 * fakeable in deterministic JVM tests).
 */
public interface HttpTransport {
    final class HttpResponse {
        public final int statusCode;
        public final String body;
        public final String retryAfterHeader;

        public HttpResponse(int statusCode, String body, String retryAfterHeader) {
            this.statusCode = statusCode;
            this.body = body;
            this.retryAfterHeader = retryAfterHeader;
        }
    }

    final class TransportException extends IOException {
        public enum Kind {
            NON_HTTPS_URL,
            TLS_ERROR,
            TIMEOUT,
            OVERSIZED_BODY,
            IO_ERROR
        }

        public final Kind kind;

        public TransportException(Kind kind, String message) {
            super(message);
            this.kind = kind;
        }

        public TransportException(Kind kind, String message, Throwable cause) {
            super(message, cause);
            this.kind = kind;
        }
    }

    HttpResponse get(String url) throws TransportException;
}
