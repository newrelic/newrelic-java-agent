package com.newrelic.collector;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CollectorConfigTest {

    @Test
    public void defaultsToUsCollectorWhenKeyHasNoRegionPrefix() {
        assertEquals("collector.newrelic.com", CollectorConfig.resolveHost("abcdef0123456789", null));
    }

    @Test
    public void derivesRegionHostFromLicenseKeyPrefix() {
        assertEquals("collector.eu01.nr-data.net", CollectorConfig.resolveHost("eu01xxabcdef", null));
    }

    @Test
    public void configuredHostAlwaysWins() {
        assertEquals("localhost", CollectorConfig.resolveHost("eu01xxabcdef", " localhost "));
    }

    @Test
    public void keyStartingWithXFallsBackToDefaultHost() {
        assertEquals("collector.newrelic.com", CollectorConfig.resolveHost("xabc", null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void blankLicenseKeyIsRejectedWithGuidance() {
        CollectorConfig.builder("  ");
    }
}
