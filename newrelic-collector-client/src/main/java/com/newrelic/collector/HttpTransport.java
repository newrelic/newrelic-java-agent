package com.newrelic.collector;

import java.io.IOException;
import java.util.Map;

/** Minimal HTTP seam so the client can be tested without a network. */
public interface HttpTransport {

    /** Posts the body and returns the response. Throws IOException on connection or timeout failures. */
    TransportResponse post(String url, Map<String, String> headers, byte[] body) throws IOException;

    void close();

    final class TransportResponse {
        private final int statusCode;
        private final String body;

        public TransportResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }

        public int getStatusCode() {
            return statusCode;
        }

        public String getBody() {
            return body;
        }
    }
}
