package com.newrelic.collector;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Immutable connection settings for {@link CollectorClient}. */
public final class CollectorConfig {
    static final String DEFAULT_HOST = "collector.newrelic.com";
    private static final Pattern REGION_PREFIX = Pattern.compile("^.+?x");

    private final String licenseKey;
    private final String host;
    private final int port;
    private final boolean plainHttpForTesting;
    private final String proxyHost;
    private final Integer proxyPort;
    private final int timeoutMillis;
    private final boolean highSecurity;
    private final String agentVersion;
    private final String userAgent;

    private CollectorConfig(Builder builder) {
        this.licenseKey = builder.licenseKey;
        this.host = resolveHost(builder.licenseKey, builder.host);
        this.port = builder.port;
        this.plainHttpForTesting = builder.plainHttpForTesting;
        this.proxyHost = builder.proxyHost;
        this.proxyPort = builder.proxyPort;
        this.timeoutMillis = builder.timeoutMillis;
        this.highSecurity = builder.highSecurity;
        this.agentVersion = builder.agentVersion;
        this.userAgent = "NewRelic-JavaOTelDistro/" + builder.agentVersion;
    }

    /**
     * A configured host always wins. Otherwise the region is the license key prefix up to the first
     * 'x' (Preconnect spec), giving collector.&lt;region&gt;.nr-data.net, else the default host.
     */
    static String resolveHost(String licenseKey, String configuredHost) {
        if (configuredHost != null && !configuredHost.trim().isEmpty()) {
            return configuredHost.trim();
        }
        if (licenseKey != null) {
            Matcher matcher = REGION_PREFIX.matcher(licenseKey.trim());
            if (matcher.find()) {
                String match = matcher.group();
                String region = match.substring(0, match.length() - 1);
                if (!region.isEmpty()) {
                    return "collector." + region + ".nr-data.net";
                }
            }
        }
        return DEFAULT_HOST;
    }

    public String getLicenseKey() {
        return licenseKey;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public boolean isPlainHttpForTesting() {
        return plainHttpForTesting;
    }

    public String getProxyHost() {
        return proxyHost;
    }

    public Integer getProxyPort() {
        return proxyPort;
    }

    public int getTimeoutMillis() {
        return timeoutMillis;
    }

    public boolean isHighSecurity() {
        return highSecurity;
    }

    public String getAgentVersion() {
        return agentVersion;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public static Builder builder(String licenseKey) {
        return new Builder(licenseKey);
    }

    public static final class Builder {
        private final String licenseKey;
        private String host;
        private int port = 443;
        private boolean plainHttpForTesting;
        private String proxyHost;
        private Integer proxyPort;
        private int timeoutMillis = 30000;
        private boolean highSecurity;
        private String agentVersion = "0.0.0";

        private Builder(String licenseKey) {
            if (licenseKey == null || licenseKey.trim().isEmpty()) {
                throw new IllegalArgumentException("A New Relic license key is required. Set it through the NEW_RELIC_LICENSE_KEY environment variable.");
            }
            this.licenseKey = licenseKey.trim();
        }

        public Builder host(String host) {
            this.host = host;
            return this;
        }

        public Builder port(int port) {
            this.port = port;
            return this;
        }

        /** Disables TLS. Only for talking to a local mock collector in tests; never use against New Relic. */
        public Builder plainHttpForTesting(boolean plainHttpForTesting) {
            this.plainHttpForTesting = plainHttpForTesting;
            return this;
        }

        public Builder proxy(String proxyHost, Integer proxyPort) {
            this.proxyHost = proxyHost;
            this.proxyPort = proxyPort;
            return this;
        }

        public Builder timeoutMillis(int timeoutMillis) {
            this.timeoutMillis = timeoutMillis;
            return this;
        }

        public Builder highSecurity(boolean highSecurity) {
            this.highSecurity = highSecurity;
            return this;
        }

        public Builder agentVersion(String agentVersion) {
            this.agentVersion = agentVersion == null ? "0.0.0" : agentVersion;
            return this;
        }

        public CollectorConfig build() {
            return new CollectorConfig(this);
        }
    }
}
