/*
 *
 *  * Copyright 2025 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.agent.instrumentation.opentelemetry.trace.config;

import com.google.common.collect.ImmutableMap;
import com.newrelic.agent.config.SystemPropertyFactory;
import com.newrelic.agent.config.SystemPropertyProvider;
import com.newrelic.api.agent.Agent;
import com.newrelic.api.agent.NewRelic;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import static com.newrelic.agent.config.SystemPropertyFactory.setSystemPropertyProvider;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.COMMA_SEPARATOR;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_ENABLED;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_ENABLED_DEFAULT;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_TRACES_ENABLED;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_TRACES_ENABLED_DEFAULT;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_TRACES_EXCLUDE;
import static com.nr.agent.instrumentation.opentelemetry.trace.config.OpenTelemetryTracesConfig.OPENTELEMETRY_TRACES_INCLUDE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static test.config.util.SaveSystemPropertyProviderRule.TestEnvironmentFacade;
import static test.config.util.SaveSystemPropertyProviderRule.TestSystemProps;

public class OpenTelemetryTracesConfigTest {
    private static final String NEW_RELIC_OPENTELEMETRY_TRACES_EXCLUDE = "NEW_RELIC_OPENTELEMETRY_TRACES_EXCLUDE";
    private static final String NEWRELIC_CONFIG_OPENTELEMETRY_TRACES_EXCLUDE = "newrelic.config.opentelemetry.traces.exclude";

    private Properties props;
    private TestSystemProps testSystemProps;
    private TestEnvironmentFacade environmentFacade;
    private SystemPropertyProvider systemPropertyProvider;

    @Before
    public void setUp() {
        props = new Properties();
        testSystemProps = new TestSystemProps();
        environmentFacade = new TestEnvironmentFacade();
        systemPropertyProvider = SystemPropertyFactory.getSystemPropertyProvider();
    }

    @Test
    public void testDefaultConfigValues() {
        // An agent with nothing configured. The instrumentation tests in this module start a real agent with
        // opentelemetry enabled, so the defaults can't be read from NewRelic.getAgent() directly.
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(Mockito.anyString(), Mockito.any())).thenAnswer(invocation -> invocation.getArgument(1));
        Mockito.when(mockAgent.getConfig().getValue(Mockito.anyString())).thenReturn(null);

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            // By default, all Traces includes/excludes are empty
            assertTrue(OpenTelemetryTracesConfig.getOpenTelemetryTracesExcludes().isEmpty());
            assertTrue(OpenTelemetryTracesConfig.getOpenTelemetryTracesIncludes().isEmpty());

            // By default, the opentelemetry traces signal is disabled
            assertFalse(OpenTelemetryTracesConfig.isOpenTelemetryEnabled());
            assertFalse(OpenTelemetryTracesConfig.isOpenTelemetryTracesEnabled());
        }
    }

    @Test
    public void testGetOpenTelemetryTracesExcludesFromYamlProps() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);

        // Comma delimited String
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_EXCLUDE)).thenReturn("foo,bar,baz");
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_INCLUDE)).thenReturn("");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            List<String> openTelemetryTracesExcludes = OpenTelemetryTracesConfig.getOpenTelemetryTracesExcludes();
            assertEquals(3, openTelemetryTracesExcludes.size());
            assertTrue(openTelemetryTracesExcludes.contains("foo"));
            assertTrue(openTelemetryTracesExcludes.contains("bar"));
            assertTrue(openTelemetryTracesExcludes.contains("baz"));
        }

        // List
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_EXCLUDE)).thenReturn(Arrays.asList("foo", "bar", "baz"));
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_INCLUDE)).thenReturn("");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            List<String> openTelemetryTracesExcludes = OpenTelemetryTracesConfig.getOpenTelemetryTracesExcludes();
            assertEquals(3, openTelemetryTracesExcludes.size());
            assertTrue(openTelemetryTracesExcludes.contains("foo"));
            assertTrue(openTelemetryTracesExcludes.contains("bar"));
            assertTrue(openTelemetryTracesExcludes.contains("baz"));
        }
    }

    @Test
    public void testGetOpenTelemetryTracesExcludesFromEnvVars() {
        environmentFacade = new TestEnvironmentFacade(ImmutableMap.of(
                NEW_RELIC_OPENTELEMETRY_TRACES_EXCLUDE, "hello,bar-baz,goodbye,foo"
        ));
        systemPropertyProvider = new SystemPropertyProvider(
                testSystemProps,
                environmentFacade
        );
        setSystemPropertyProvider(systemPropertyProvider);

        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_EXCLUDE)).thenReturn(environmentFacade.getenv(
                NEW_RELIC_OPENTELEMETRY_TRACES_EXCLUDE));
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_INCLUDE)).thenReturn("");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            List<String> openTelemetryTracesExcludes = OpenTelemetryTracesConfig.getOpenTelemetryTracesExcludes();
            assertEquals(4, openTelemetryTracesExcludes.size());
            assertTrue(openTelemetryTracesExcludes.contains("hello"));
            assertTrue(openTelemetryTracesExcludes.contains("bar-baz"));
            assertTrue(openTelemetryTracesExcludes.contains("goodbye"));
            assertTrue(openTelemetryTracesExcludes.contains("foo"));
        }
    }

    @Test
    public void testExcludeTracesFromSystemProps() {
        props.put(NEWRELIC_CONFIG_OPENTELEMETRY_TRACES_EXCLUDE, "apple,banana,boat");
        testSystemProps = new TestSystemProps(props);
        systemPropertyProvider = new SystemPropertyProvider(
                testSystemProps,
                environmentFacade
        );
        setSystemPropertyProvider(systemPropertyProvider);

        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_EXCLUDE)).thenReturn(testSystemProps.getSystemProperty(
                NEWRELIC_CONFIG_OPENTELEMETRY_TRACES_EXCLUDE));
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_INCLUDE)).thenReturn("");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            List<String> openTelemetryTracesExcludes = OpenTelemetryTracesConfig.getOpenTelemetryTracesExcludes();
            assertEquals(3, openTelemetryTracesExcludes.size());
            assertTrue(openTelemetryTracesExcludes.contains("apple"));
            assertTrue(openTelemetryTracesExcludes.contains("banana"));
            assertTrue(openTelemetryTracesExcludes.contains("boat"));
        }
    }

    @Test
    public void testIsOpenTelemetryTracerDisabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_EXCLUDE)).thenReturn("foo");
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_INCLUDE)).thenReturn("");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            // The 'foo' tracer is disabled because it is in the exclude list
            assertTrue(OpenTelemetryTracesConfig.isOpenTelemetryTracerDisabled("foo"));
            // The 'bar' tracer is enabled
            assertFalse(OpenTelemetryTracesConfig.isOpenTelemetryTracerDisabled("bar"));
        }
    }

    @Test
    public void testGetUniqueStringsFromString() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue("test")).thenReturn("one,two, three , four, five,six");

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            List<String> splitStrings = OpenTelemetryTracesConfig.getUniqueStrings("test", COMMA_SEPARATOR);
            assertEquals(6, splitStrings.size());
            assertTrue(splitStrings.contains("one"));
            assertTrue(splitStrings.contains("two"));
            assertTrue(splitStrings.contains("three"));
            assertTrue(splitStrings.contains("four"));
            assertTrue(splitStrings.contains("five"));
            assertTrue(splitStrings.contains("six"));
        }
    }

    @Test
    public void testOpenTelemetryEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_ENABLED, OPENTELEMETRY_ENABLED_DEFAULT)).thenReturn(true);

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            assertTrue(OpenTelemetryTracesConfig.isOpenTelemetryEnabled());
        }
    }

    @Test
    public void testOpenTelemetryEnabledFalse() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_ENABLED, OPENTELEMETRY_ENABLED_DEFAULT)).thenReturn(false);
        // Set the traces signal as enabled
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_ENABLED, OPENTELEMETRY_TRACES_ENABLED_DEFAULT)).thenReturn(true);

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            assertFalse(OpenTelemetryTracesConfig.isOpenTelemetryEnabled());
            // The traces signal will evaluate as disabled since opentelemetry.enabled is false
            assertFalse(OpenTelemetryTracesConfig.isOpenTelemetryTracesEnabled());
        }
    }

    @Test
    public void testOpenTelemetryTracesEnabled() {
        Agent mockAgent = Mockito.mock(Agent.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_ENABLED, OPENTELEMETRY_ENABLED_DEFAULT)).thenReturn(true);
        Mockito.when(mockAgent.getConfig().getValue(OPENTELEMETRY_TRACES_ENABLED, OPENTELEMETRY_TRACES_ENABLED_DEFAULT)).thenReturn(true);

        try (MockedStatic<NewRelic> mockNewRelic = Mockito.mockStatic(NewRelic.class)) {
            mockNewRelic.when(NewRelic::getAgent).thenReturn(mockAgent);
            assertTrue(OpenTelemetryTracesConfig.isOpenTelemetryTracesEnabled());
        }
    }
}
