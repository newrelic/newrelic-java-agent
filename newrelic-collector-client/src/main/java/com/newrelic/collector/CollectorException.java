package com.newrelic.collector;

/**
 * Base type for failures talking to the New Relic collector. Subclasses describe what the
 * lifecycle should do next (reconnect, shut down, retry the data later, or discard it).
 */
public class CollectorException extends Exception {
    private static final long serialVersionUID = 1L;

    public CollectorException(String message) {
        super(message);
    }

    public CollectorException(String message, Throwable cause) {
        super(message, cause);
    }

    /** HTTP 401. The license key was rejected; reconnect with backoff. */
    public static class LicenseException extends CollectorException {
        private static final long serialVersionUID = 1L;

        public LicenseException(String message) {
            super(message);
        }
    }

    /** HTTP 409. The collector wants the agent to start a new session. */
    public static class ForceRestartException extends CollectorException {
        private static final long serialVersionUID = 1L;

        public ForceRestartException(String message) {
            super(message);
        }
    }

    /** HTTP 410. The collector wants the agent to stop reporting. */
    public static class ForceDisconnectException extends CollectorException {
        private static final long serialVersionUID = 1L;

        public ForceDisconnectException(String message) {
            super(message);
        }
    }

    /** The payload was larger than the collector allows; it is never retryable. */
    public static class PayloadTooLargeException extends CollectorException {
        private static final long serialVersionUID = 1L;

        public PayloadTooLargeException(String message) {
            super(message);
        }
    }

    /** Any other non-2xx response, or a transport failure (status code 0). */
    public static class HttpException extends CollectorException {
        private static final long serialVersionUID = 1L;
        private final int statusCode;

        public HttpException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public HttpException(String message, Throwable cause) {
            super(message, cause);
            this.statusCode = 0;
        }

        public int getStatusCode() {
            return statusCode;
        }

        /**
         * 408, 429, 500 and 503 and I/O failures keep the harvest data for the next cycle.
         * Everything else is discarded (Collector-Response-Handling spec).
         */
        public boolean isRetryable() {
            return statusCode == 0 || statusCode == 408 || statusCode == 429 || statusCode == 500 || statusCode == 503;
        }
    }
}
