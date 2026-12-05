package com.newrelic.collector;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** The parts of the connect response the distro uses; the full map is kept for anything else. */
public final class ConnectResponse {
    public static final long DEFAULT_MAX_PAYLOAD_BYTES = 1_000_000L;
    public static final long DEFAULT_REPORT_PERIOD_MILLIS = 60_000L;
    public static final double DEFAULT_APDEX_T = 0.5d;

    private final Map<String, Object> raw;
    private final String runId;
    private final long maxPayloadSizeInBytes;
    private final Map<String, String> requestHeadersMap;
    private final String entityGuid;
    private final Map<String, Object> otlpResourceAttributes;
    private final long reportPeriodMillis;
    private final Map<String, Long> harvestLimits;
    private final long spanReportPeriodMillis;
    private final long spanHarvestLimit;
    private final double apdexT;

    @SuppressWarnings("unchecked")
    public ConnectResponse(Map<String, Object> raw) throws CollectorException {
        this.raw = Collections.unmodifiableMap(new HashMap<>(raw));
        Object run = raw.get("agent_run_id");
        if (run == null) {
            throw new CollectorException("The connect response did not contain agent_run_id. Check that the license key and account are valid.");
        }
        this.runId = String.valueOf(run);
        this.maxPayloadSizeInBytes = asLong(raw.get("max_payload_size_in_bytes"), DEFAULT_MAX_PAYLOAD_BYTES);

        Map<String, String> headers = new HashMap<>();
        Object headerMap = raw.get("request_headers_map");
        if (headerMap instanceof Map) {
            for (Map.Entry<Object, Object> entry : ((Map<Object, Object>) headerMap).entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    headers.put(entry.getKey().toString(), entry.getValue().toString());
                }
            }
        }
        this.requestHeadersMap = Collections.unmodifiableMap(headers);

        this.entityGuid = raw.get("entity_guid") == null ? null : raw.get("entity_guid").toString();
        Object otlp = raw.get("otlp_resource_attributes");
        this.otlpResourceAttributes = otlp instanceof Map ? Collections.unmodifiableMap(new HashMap<>((Map<String, Object>) otlp)) : Collections.<String, Object>emptyMap();

        long period = DEFAULT_REPORT_PERIOD_MILLIS;
        Map<String, Long> limits = new HashMap<>();
        Object eventConfig = raw.get("event_harvest_config");
        if (eventConfig instanceof Map) {
            Map<String, Object> eventMap = (Map<String, Object>) eventConfig;
            period = asLong(eventMap.get("report_period_ms"), period);
            Object harvestLimitMap = eventMap.get("harvest_limits");
            if (harvestLimitMap instanceof Map) {
                for (Map.Entry<Object, Object> entry : ((Map<Object, Object>) harvestLimitMap).entrySet()) {
                    if (entry.getValue() instanceof Number) {
                        limits.put(entry.getKey().toString(), ((Number) entry.getValue()).longValue());
                    }
                }
            }
        }
        this.reportPeriodMillis = period;
        this.harvestLimits = Collections.unmodifiableMap(limits);

        long spanPeriod = period;
        long spanLimit = limits.containsKey("span_event_data") ? limits.get("span_event_data") : 2000L;
        Object spanConfig = raw.get("span_event_harvest_config");
        if (spanConfig instanceof Map) {
            Map<String, Object> spanMap = (Map<String, Object>) spanConfig;
            spanPeriod = asLong(spanMap.get("report_period_ms"), spanPeriod);
            spanLimit = asLong(spanMap.get("harvest_limit"), spanLimit);
        }
        this.spanReportPeriodMillis = spanPeriod;
        this.spanHarvestLimit = spanLimit;
        Object apdex = raw.get("apdex_t");
        this.apdexT = apdex instanceof Number && ((Number) apdex).doubleValue() > 0 ? ((Number) apdex).doubleValue() : DEFAULT_APDEX_T;
    }

    private static long asLong(Object value, long defaultValue) {
        return value instanceof Number ? ((Number) value).longValue() : defaultValue;
    }

    public String getRunId() {
        return runId;
    }

    public long getMaxPayloadSizeInBytes() {
        return maxPayloadSizeInBytes;
    }

    public Map<String, String> getRequestHeadersMap() {
        return requestHeadersMap;
    }

    public String getEntityGuid() {
        return entityGuid;
    }

    public Map<String, Object> getOtlpResourceAttributes() {
        return otlpResourceAttributes;
    }

    public long getReportPeriodMillis() {
        return reportPeriodMillis;
    }

    /** Limit for an endpoint such as log_event_data, or the supplied default when the collector sent none. */
    public long getHarvestLimit(String endpoint, long defaultLimit) {
        Long limit = harvestLimits.get(endpoint);
        return limit == null ? defaultLimit : limit;
    }

    public long getSpanReportPeriodMillis() {
        return spanReportPeriodMillis;
    }

    public long getSpanHarvestLimit() {
        return spanHarvestLimit;
    }

    /** The Apdex threshold in seconds; the collector sends it on connect. */
    public double getApdexT() {
        return apdexT;
    }

    public Map<String, Object> getRaw() {
        return raw;
    }
}
