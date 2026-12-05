package com.newrelic.collector;

/** What the caller of {@link CollectorLifecycle#send} should do with the data it tried to send. */
public enum SendResult {
    /** The collector accepted the data. */
    SENT,
    /** Keep the data and try again on the next harvest. */
    RETRY_LATER,
    /** Drop the data; resending it would not help. */
    DISCARD,
    /** Not connected yet (or any more). Keep the data, bounded by the caller's reservoir. */
    NOT_CONNECTED
}
