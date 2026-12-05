package com.newrelic.collector;

/** Notified by {@link CollectorLifecycle} when a session starts or ends. Implementations must not block. */
public interface ConnectionListener {

    void connected(ConnectResponse response);

    /** The session ended because the collector asked the agent to stop (HTTP 410) or the lifecycle was shut down. */
    void disconnected();
}
