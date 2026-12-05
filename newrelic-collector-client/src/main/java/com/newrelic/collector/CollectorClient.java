package com.newrelic.collector;

import org.json.simple.JSONValue;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.GZIPOutputStream;

/**
 * Speaks protocol version 17 to the New Relic collector: preconnect, connect, data sends and shutdown.
 * It holds no agent singletons; the caller supplies the startup options and the payloads.
 */
public class CollectorClient {
    static final String PROTOCOL_VERSION = "17";
    static final String ERROR_DATA = "error_data";

    private final CollectorConfig config;
    private final HttpTransport transport;
    private final Logger logger;

    private volatile String dataHost;
    private volatile ConnectResponse connectResponse;

    public CollectorClient(CollectorConfig config, HttpTransport transport, Logger logger) {
        this.config = config;
        this.transport = transport;
        this.logger = logger;
        this.dataHost = config.getHost();
    }

    public static CollectorClient create(CollectorConfig config, Logger logger) {
        HttpTransport transport = new ApacheHttpTransport(config.getProxyHost(), config.getProxyPort(), config.getTimeoutMillis(), config.getUserAgent());
        return new CollectorClient(config, transport, logger);
    }

    /** Step 1. Always goes to the configured or region-derived host, never to a previous redirect host. */
    public void preconnect() throws CollectorException {
        Map<String, Object> request = new HashMap<>();
        request.put("high_security", config.isHighSecurity());
        Object result = invoke(config.getHost(), "preconnect", null, Collections.singletonList(request), Collections.<String, String>emptyMap());
        if (result instanceof Map) {
            Object redirect = ((Map<?, ?>) result).get("redirect_host");
            if (redirect != null && !redirect.toString().isEmpty()) {
                dataHost = redirect.toString();
                logger.log(Level.FINE, "Collector redirect host is {0}", dataHost);
                return;
            }
        }
        throw new CollectorException("The collector preconnect response did not include redirect_host. Check the configured host and license key.");
    }

    /** Step 2. Sends the startup options and records the run id and server-side settings. */
    public ConnectResponse connect(Map<String, Object> startupOptions) throws CollectorException {
        Object result = invoke(dataHost, "connect", null, Collections.singletonList(startupOptions), Collections.<String, String>emptyMap());
        if (!(result instanceof Map)) {
            throw new CollectorException("The collector connect response was empty or malformed. Check connectivity and retry.");
        }
        @SuppressWarnings("unchecked")
        ConnectResponse response = new ConnectResponse((Map<String, Object>) result);
        this.connectResponse = response;
        return response;
    }

    /** Step 3 onward: any data endpoint. The run id is added to the URL. Returns the collector's return_value. */
    public Object send(String method, Object payload) throws CollectorException {
        ConnectResponse current = connectResponse;
        if (current == null) {
            throw new CollectorException("Cannot send " + method + " before connecting to the collector.");
        }
        return invoke(dataHost, method, current.getRunId(), payload, current.getRequestHeadersMap());
    }

    /** Tells the collector the session is over, then forgets the run id. Never throws. */
    public void shutdown() {
        ConnectResponse current = connectResponse;
        if (current != null) {
            try {
                invoke(dataHost, "shutdown", current.getRunId(), java.util.Arrays.asList(current.getRunId(), System.currentTimeMillis()),
                        current.getRequestHeadersMap());
            } catch (CollectorException e) {
                logger.log(Level.FINE, "Collector shutdown call failed: {0}. The session will expire on its own.", e.getMessage());
            }
        }
        connectResponse = null;
    }

    public void close() {
        transport.close();
    }

    public ConnectResponse getConnectResponse() {
        return connectResponse;
    }

    public void clearConnection() {
        connectResponse = null;
        dataHost = config.getHost();
    }

    private Object invoke(String host, String method, String runId, Object payload, Map<String, String> extraHeaders) throws CollectorException {
        byte[] body;
        try {
            body = gzip(payload);
        } catch (IOException e) {
            throw new CollectorException("Could not serialize the " + method + " payload.", e);
        }
        ConnectResponse current = connectResponse;
        long maxPayload = current == null ? ConnectResponse.DEFAULT_MAX_PAYLOAD_BYTES : current.getMaxPayloadSizeInBytes();
        if (!ERROR_DATA.equals(method) && body.length > maxPayload) {
            throw new CollectorException.PayloadTooLargeException("The " + method + " payload is " + body.length + " bytes, over the collector limit of "
                    + maxPayload + ". The data was dropped; reduce the harvest limit.");
        }

        Map<String, String> headers = new HashMap<>(extraHeaders);
        headers.put("Content-Type", "application/json");
        headers.put("Content-Encoding", "gzip");
        headers.put("Accept-Encoding", "gzip");

        HttpTransport.TransportResponse response;
        try {
            response = transport.post(buildUrl(host, method, runId), headers, body);
        } catch (IOException e) {
            throw new CollectorException.HttpException("Could not reach the collector for " + method + ": " + e.getMessage()
                    + ". Check network access and proxy settings.", e);
        }
        return handle(method, response);
    }

    private Object handle(String method, HttpTransport.TransportResponse response) throws CollectorException {
        int status = response.getStatusCode();
        if (status >= 200 && status < 300) {
            return parseReturnValue(method, response.getBody());
        }
        switch (status) {
            case 401:
                throw new CollectorException.LicenseException("The collector rejected the license key (HTTP 401) on " + method + ". Check NEW_RELIC_LICENSE_KEY.");
            case 409:
                throw new CollectorException.ForceRestartException("The collector asked the agent to restart its session (HTTP 409) on " + method + ".");
            case 410:
                throw new CollectorException.ForceDisconnectException("The collector asked the agent to stop reporting (HTTP 410) on " + method + ".");
            case 413:
                throw new CollectorException.PayloadTooLargeException("The collector rejected the " + method + " payload as too large (HTTP 413). The data was dropped.");
            default:
                throw new CollectorException.HttpException(status, "The collector returned HTTP " + status + " for " + method + ".");
        }
    }

    private Object parseReturnValue(String method, String body) throws CollectorException {
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        try {
            Object parsed = new JSONParser().parse(body);
            if (parsed instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) parsed;
                if (map.containsKey("exception")) {
                    throw new CollectorException("The collector reported an exception for " + method + ": " + map.get("exception"));
                }
                return map.get("return_value");
            }
            return parsed;
        } catch (ParseException e) {
            throw new CollectorException("The collector response for " + method + " was not valid JSON.", e);
        }
    }

    String buildUrl(String host, String method, String runId) {
        StringBuilder url = new StringBuilder(config.isPlainHttpForTesting() ? "http://" : "https://")
                .append(host).append(':').append(config.getPort())
                .append("/agent_listener/invoke_raw_method?method=").append(method)
                .append("&license_key=").append(encode(config.getLicenseKey()))
                .append("&marshal_format=json&protocol_version=").append(PROTOCOL_VERSION);
        if (runId != null) {
            url.append("&run_id=").append(encode(runId));
        }
        return url.toString();
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 is always available", e);
        }
    }

    private static byte[] gzip(Object payload) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(512);
        try (OutputStreamWriter writer = new OutputStreamWriter(new GZIPOutputStream(bytes), StandardCharsets.UTF_8)) {
            JSONValue.writeJSONString(payload, writer);
        }
        return bytes.toByteArray();
    }
}
