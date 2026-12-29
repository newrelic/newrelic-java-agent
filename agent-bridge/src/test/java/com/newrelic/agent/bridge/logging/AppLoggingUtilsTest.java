/*
 *
 *  * Copyright 2022 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.newrelic.agent.bridge.logging;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.Agent;
import com.newrelic.api.agent.NewRelic;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public class AppLoggingUtilsTest {

    @Test
    public void testUrlEncoding() {
        final String ENCODED_PIPE = "%7C";
        final String ENCODED_SPACE = "+";
        // The main goal of the encoding is to eliminate | characters from the entity.name as | is used as
        // the BLOB_DELIMITER for separating the agent metadata attributes that are appended to log files
        final String valueToEncode = "|My Application|";
        final String expectedEncodedValue = ENCODED_PIPE + "My" + ENCODED_SPACE + "Application" + ENCODED_PIPE;

        String encodedValue = AppLoggingUtils.urlEncode(valueToEncode);

        Assert.assertEquals(expectedEncodedValue, encodedValue);
    }

    @Test
    public void urlEncode_withEncodingError_returnsOriginalString() {
        final String valueToEncode = "|My Application|";

        try (MockedStatic<URLEncoder> mockUrlEncoder = Mockito.mockStatic(URLEncoder.class)) {
            mockUrlEncoder.when(() -> URLEncoder.encode(valueToEncode, StandardCharsets.UTF_8.toString())).thenThrow(UnsupportedEncodingException.class);

            Assert.assertEquals(valueToEncode, AppLoggingUtils.urlEncode(valueToEncode));
        }
    }

    @Test
    public void getLinkingMetadataBlob_withNonNullMetadata_createsProperlyFormattedBlob() {
        com.newrelic.agent.bridge.Agent mockAgent = Mockito.mock(com.newrelic.agent.bridge.Agent.class);

        Map<String, String> metadataMap = new HashMap<>();
        metadataMap.put(AppLoggingUtils.ENTITY_GUID, "1234");
        metadataMap.put(AppLoggingUtils.HOSTNAME, "host");
        metadataMap.put(AppLoggingUtils.TRACE_ID, "9876");
        metadataMap.put(AppLoggingUtils.SPAN_ID, "567");
        metadataMap.put(AppLoggingUtils.ENTITY_NAME, "name");

        Mockito.when(mockAgent.getLogLinkingMetadata()).thenReturn(metadataMap);
        com.newrelic.agent.bridge.Agent originalAgent = AgentBridge.agent;
        AgentBridge.agent = mockAgent;
        try {
            Assert.assertEquals(" NR-LINKING|1234|host|9876|567|name|", AppLoggingUtils.getLinkingMetadataBlob());
        } finally {
            AgentBridge.agent = originalAgent;
        }
    }

    @Test
    public void getLinkingMetadataBlob_withNullMetadata_createsSparseBlob() {
        com.newrelic.agent.bridge.Agent mockAgent = Mockito.mock(com.newrelic.agent.bridge.Agent.class);

        Mockito.when(mockAgent.getLogLinkingMetadata()).thenReturn(null);
        com.newrelic.agent.bridge.Agent originalAgent = AgentBridge.agent;
        AgentBridge.agent = mockAgent;
        try {
            Assert.assertEquals(" NR-LINKING|", AppLoggingUtils.getLinkingMetadataBlob());
        } finally {
            AgentBridge.agent = originalAgent;
        }
    }

    @Test
    public void getLinkingMetadataBlob_withKubernetesMetadata_appendsKubernetesAttributes() {
        com.newrelic.agent.bridge.Agent mockAgent = Mockito.mock(com.newrelic.agent.bridge.Agent.class);

        Map<String, String> metadataMap = new HashMap<>();
        metadataMap.put(AppLoggingUtils.ENTITY_GUID, "1234");
        metadataMap.put(AppLoggingUtils.HOSTNAME, "host");
        metadataMap.put(AppLoggingUtils.TRACE_ID, "9876");
        metadataMap.put(AppLoggingUtils.SPAN_ID, "567");
        metadataMap.put(AppLoggingUtils.ENTITY_NAME, "name");
        metadataMap.put(AppLoggingUtils.K8S_CLUSTER_NAME, "my-cluster");
        metadataMap.put(AppLoggingUtils.K8S_NAMESPACE_NAME, "my-namespace");
        metadataMap.put(AppLoggingUtils.K8S_POD_NAME, "my-pod");
        metadataMap.put(AppLoggingUtils.K8S_NODE_NAME, "my-node");
        metadataMap.put(AppLoggingUtils.K8S_DEPLOYMENT_NAME, "my-deployment");
        metadataMap.put(AppLoggingUtils.K8S_REPLICASET_NAME, "my-replicaset");
        metadataMap.put(AppLoggingUtils.K8S_CONTAINER_NAME, "my-container");
        metadataMap.put(AppLoggingUtils.K8S_CONTAINER_IMAGE_NAME, "my-image");

        Mockito.when(mockAgent.getLogLinkingMetadata()).thenReturn(metadataMap);
        com.newrelic.agent.bridge.Agent originalAgent = AgentBridge.agent;
        AgentBridge.agent = mockAgent;
        try {
            Assert.assertEquals(" NR-LINKING|1234|host|9876|567|name|my-cluster|my-namespace|my-pod|my-node|my-deployment|my-replicaset|my-container|my-image|",
                    AppLoggingUtils.getLinkingMetadataBlob());
        } finally {
            AgentBridge.agent = originalAgent;
        }
    }

    @Test
    public void isApplicationLoggingEnabled_returnsTrueIfEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.enabled", true)).thenReturn(true);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertTrue(AppLoggingUtils.isApplicationLoggingEnabled());
        }
    }

    @Test
    public void isApplicationLoggingEnabled_returnsFalseIfDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.enabled", true)).thenReturn(false);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertFalse(AppLoggingUtils.isApplicationLoggingEnabled());
        }
    }
    @Test
    public void isApplicationLoggingMetricsEnabled_returnsTrueIfEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.metrics.enabled", true)).thenReturn(true);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertTrue(AppLoggingUtils.isApplicationLoggingMetricsEnabled());
        }
    }

    @Test
    public void isApplicationLoggingMetricsEnabled_returnsFalseIfDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.metrics.enabled", true)).thenReturn(false);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertFalse(AppLoggingUtils.isApplicationLoggingMetricsEnabled());
        }
    }
    @Test
    public void isApplicationLoggingForwardingEnabled_returnsTrueIfEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.forwarding.enabled", true)).thenReturn(true);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertTrue(AppLoggingUtils.isApplicationLoggingForwardingEnabled());
        }
    }

    @Test
    public void isApplicationLoggingForwardingEnabled_returnsFalseIfDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.forwarding.enabled", true)).thenReturn(false);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertFalse(AppLoggingUtils.isApplicationLoggingForwardingEnabled());
        }
    }
    @Test
    public void isApplicationLoggingLocalDecoratingEnabled_returnsTrueIfEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.local_decorating.enabled", false)).thenReturn(true);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertTrue(AppLoggingUtils.isApplicationLoggingLocalDecoratingEnabled());
        }
    }

    @Test
    public void isApplicationLoggingLocalDecoratingEnabled_returnsFalseIfDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.local_decorating.enabled", false)).thenReturn(false);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertFalse(AppLoggingUtils.isApplicationLoggingLocalDecoratingEnabled());
        }
    }
    @Test
    public void isAppLoggingContextDataEnabled_returnsTrueIfEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.forwarding.context_data.enabled", false)).thenReturn(true);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertTrue(AppLoggingUtils.isAppLoggingContextDataEnabled());
        }
    }

    @Test
    public void isAppLoggingContextDataEnabled_returnsFalseIfDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        Mockito.when(mockAgent.getConfig().getValue("application_logging.forwarding.context_data.enabled", false)).thenReturn(false);
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);

            Assert.assertFalse(AppLoggingUtils.isAppLoggingContextDataEnabled());
        }
    }

    private static final String DENYLIST_KEY = "application_logging.forwarding.log_level_denylist";

    /**
     * Calls reportLoggedErrorIfEnabled with the given settings and returns the mocked NewRelic API for verification
     * via the supplied verifier.
     */
    private void reportLoggedError(boolean captureErrors, String denylist, String level, String message, Throwable throwable,
            Consumer<MockedStatic<NewRelic>> verifier) {
        com.newrelic.agent.bridge.Agent mockBridgeAgent = Mockito.mock(com.newrelic.agent.bridge.Agent.class);
        Mockito.when(mockBridgeAgent.isLogErrorCaptureEnabled()).thenReturn(captureErrors);
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(DENYLIST_KEY, "")).thenReturn(denylist);

        com.newrelic.agent.bridge.Agent originalAgent = AgentBridge.agent;
        AgentBridge.agent = mockBridgeAgent;
        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            AppLoggingUtils.reportLoggedErrorIfEnabled(level, message, throwable);
            verifier.accept(mockNewRelic);
        } finally {
            AgentBridge.agent = originalAgent;
        }
    }

    private static void verifyNoErrorReported(MockedStatic<NewRelic> mockNewRelic) {
        mockNewRelic.verify(() -> NewRelic.noticeError(Mockito.any(Throwable.class)), Mockito.never());
        mockNewRelic.verify(() -> NewRelic.noticeError(Mockito.anyString()), Mockito.never());
    }

    @Test
    public void reportLoggedErrorIfEnabled_withThrowableAndMessage_reportsOnlyThrowable() {
        Throwable throwable = new RuntimeException("boom");
        reportLoggedError(true, "", "ERROR", "message", throwable, mockNewRelic -> {
            mockNewRelic.verify(() -> NewRelic.noticeError(throwable));
            mockNewRelic.verify(() -> NewRelic.noticeError(Mockito.anyString()), Mockito.never());
        });
    }

    @Test
    public void reportLoggedErrorIfEnabled_withMessageOnly_reportsMessage() {
        reportLoggedError(true, "", "ERROR", "something failed", null,
                mockNewRelic -> mockNewRelic.verify(() -> NewRelic.noticeError("something failed")));
    }

    @Test
    public void reportLoggedErrorIfEnabled_errorLevels_areReported() {
        for (String level : new String[] { "ERROR", "FATAL", "CRITICAL", "SEVERE", "error", "ERROR2", "FATAL4", " Error " }) {
            reportLoggedError(true, "", level, "message", null,
                    mockNewRelic -> mockNewRelic.verify(() -> NewRelic.noticeError("message")));
        }
    }

    @Test
    public void reportLoggedErrorIfEnabled_nonErrorLevels_areNotReported() {
        for (String level : new String[] { "WARN", "WARNING", "INFO", "DEBUG", "TRACE", "FINE", "UNKNOWN", "" }) {
            reportLoggedError(true, "", level, "message", new RuntimeException(), AppLoggingUtilsTest::verifyNoErrorReported);
        }
    }

    @Test
    public void reportLoggedErrorIfEnabled_captureErrorsDisabled_doesNotReport() {
        reportLoggedError(false, "", "ERROR", "message", new RuntimeException(), AppLoggingUtilsTest::verifyNoErrorReported);
    }

    @Test
    public void reportLoggedErrorIfEnabled_levelInDenylist_doesNotReport() {
        reportLoggedError(true, "info, error", "ERROR", "message", new RuntimeException(), AppLoggingUtilsTest::verifyNoErrorReported);
        reportLoggedError(true, "FATAL", "fatal", "message", null, AppLoggingUtilsTest::verifyNoErrorReported);
    }

    @Test
    public void reportLoggedErrorIfEnabled_levelNotInDenylist_reports() {
        reportLoggedError(true, "info, debug", "ERROR", "message", null,
                mockNewRelic -> mockNewRelic.verify(() -> NewRelic.noticeError("message")));
    }

    @Test
    public void reportLoggedErrorIfEnabled_nullLevel_doesNotReport() {
        reportLoggedError(true, "", null, "message", new RuntimeException(), AppLoggingUtilsTest::verifyNoErrorReported);
    }

    @Test
    public void reportLoggedErrorIfEnabled_noThrowableAndNoMessage_doesNotReport() {
        reportLoggedError(true, "", "ERROR", null, null, AppLoggingUtilsTest::verifyNoErrorReported);
        reportLoggedError(true, "", "ERROR", "", null, AppLoggingUtilsTest::verifyNoErrorReported);
    }

    @Test
    public void isApplicationLoggingCaptureErrorsEnabled_usesAgentBridgeValue() {
        com.newrelic.agent.bridge.Agent mockBridgeAgent = Mockito.mock(com.newrelic.agent.bridge.Agent.class);
        Mockito.when(mockBridgeAgent.isLogErrorCaptureEnabled()).thenReturn(true, false);
        com.newrelic.agent.bridge.Agent originalAgent = AgentBridge.agent;
        AgentBridge.agent = mockBridgeAgent;
        try {
            Assert.assertTrue(AppLoggingUtils.isApplicationLoggingCaptureErrorsEnabled());
            Assert.assertFalse(AppLoggingUtils.isApplicationLoggingCaptureErrorsEnabled());
        } finally {
            AgentBridge.agent = originalAgent;
        }
    }

}
