package com.newrelic.collector;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.GZIPInputStream;

/** In-process stand-in for the collector. Records every request and lets a test force a status per method. */
class MockCollector {
    static final class Request {
        final String method;
        final String query;
        final String body;

        Request(String method, String query, String body) {
            this.method = method;
            this.query = query;
            this.body = body;
        }
    }

    private final HttpServer server;
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> forcedStatus = new ConcurrentHashMap<>();

    MockCollector() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/agent_listener/invoke_raw_method", this::handle);
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    void forceStatus(String method, int status) {
        forcedStatus.put(method, status);
    }

    void clearForcedStatus(String method) {
        forcedStatus.remove(method);
    }

    List<Request> requests() {
        return requests;
    }

    long count(String method) {
        long count = 0;
        for (Request request : requests) {
            if (request.method.equals(method)) {
                count++;
            }
        }
        return count;
    }

    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        String method = null;
        for (String pair : query.split("&")) {
            if (pair.startsWith("method=")) {
                method = pair.substring("method=".length());
            }
        }
        String body = readBody(exchange);
        requests.add(new Request(method, query, body));

        Integer forced = forcedStatus.get(method);
        int status = forced == null ? 200 : forced;
        String response = "{}";
        if (status == 200) {
            if ("preconnect".equals(method)) {
                response = "{\"return_value\":{\"redirect_host\":\"127.0.0.1\"}}";
            } else if ("connect".equals(method)) {
                response = "{\"return_value\":{\"agent_run_id\":\"run-1\",\"entity_guid\":\"GUID-1\","
                        + "\"max_payload_size_in_bytes\":1000000,"
                        + "\"event_harvest_config\":{\"report_period_ms\":5000,\"harvest_limits\":{\"log_event_data\":833,\"span_event_data\":1000}},"
                        + "\"otlp_resource_attributes\":{\"tags.team\":\"spike\"}}}";
            } else {
                response = "{\"return_value\":null}";
            }
        }
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        InputStream in = exchange.getRequestBody();
        if ("gzip".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Encoding"))) {
            in = new GZIPInputStream(in);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
