package com.newrelic.collector;

import org.apache.http.HttpHost;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** {@link HttpTransport} backed by Apache HttpClient 4.x, which transparently gunzips responses. */
public class ApacheHttpTransport implements HttpTransport {
    private final CloseableHttpClient client;

    public ApacheHttpTransport(String proxyHost, Integer proxyPort, int timeoutMillis, String userAgent) {
        RequestConfig.Builder requestConfig = RequestConfig.custom()
                .setConnectTimeout(timeoutMillis)
                .setSocketTimeout(timeoutMillis)
                .setConnectionRequestTimeout(timeoutMillis);
        if (proxyHost != null && !proxyHost.isEmpty() && proxyPort != null) {
            requestConfig.setProxy(new HttpHost(proxyHost, proxyPort));
        }
        this.client = HttpClients.custom()
                .setUserAgent(userAgent)
                .setDefaultRequestConfig(requestConfig.build())
                .setMaxConnTotal(2)
                .setMaxConnPerRoute(2)
                .build();
    }

    @Override
    public TransportResponse post(String url, Map<String, String> headers, byte[] body) throws IOException {
        HttpPost request = new HttpPost(url);
        for (Map.Entry<String, String> header : headers.entrySet()) {
            request.setHeader(header.getKey(), header.getValue());
        }
        request.setEntity(new ByteArrayEntity(body));
        try (CloseableHttpResponse response = client.execute(request)) {
            String responseBody = response.getEntity() == null ? "" : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            return new TransportResponse(response.getStatusLine().getStatusCode(), responseBody);
        }
    }

    @Override
    public void close() {
        try {
            client.close();
        } catch (IOException ignored) {
            // Nothing useful to do while shutting down; the JVM is exiting or the client is being replaced.
        }
    }
}
