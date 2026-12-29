package com.newrelic.agent.config;

import com.newrelic.agent.SaveSystemPropertyProviderRule;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.math.BigInteger;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ApplicationLoggingForwardingConfigTest {
    private static final int TEST_MAX_SAMPLES_STORED = 5000;
    @Rule
    public SaveSystemPropertyProviderRule saveSystemPropertyProviderRule = new SaveSystemPropertyProviderRule();
    private Map<String, Object> localProps;

    @Before
    public void setup() {
        localProps = new HashMap<>();
    }

    @Test
    public void defaultForwardingConfig() {
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps, ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT,
                false, false);
        assertTrue(config.getEnabled());
        assertFalse(config.isAutoAppNamingAssociationEnabled());
        assertTrue(config.getLogLevelDenylist().isEmpty());
    }

    @Test
    public void testMaxSamplesStoredDefaultValue() {
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps, ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT,
                false, false);
        assertEquals(ApplicationLoggingForwardingConfig.DEFAULT_MAX_SAMPLES_STORED, config.getMaxSamplesStored());
    }

    @Test
    public void testMaxSamplesStoredDefaultValueIfValueTooLargeForInteger() {
        Map<String, Object> maxSamplesStoreTooLarge = new HashMap<>(localProps);
        maxSamplesStoreTooLarge.put(ApplicationLoggingForwardingConfig.MAX_SAMPLES_STORED, new BigInteger("9999999999999999999999"));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(maxSamplesStoreTooLarge,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT,
                false, false);
        assertEquals(ApplicationLoggingForwardingConfig.DEFAULT_MAX_SAMPLES_STORED, config.getMaxSamplesStored());
    }

    @Test
    public void testMaxSamplesStoredNotDefaultValue() {
        localProps.put(ApplicationLoggingForwardingConfig.MAX_SAMPLES_STORED, TEST_MAX_SAMPLES_STORED);
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps, ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT,
                false, false);
        assertEquals(TEST_MAX_SAMPLES_STORED, config.getMaxSamplesStored());
    }

    @Test
    public void testLogLevelDenylistTrimsAndNormalizesInputs(){
        String inputDenylist = "     beep, BOp, boOOp";

        Set<String> expectedDenylist = new HashSet<>();
        expectedDenylist.add("BEEP");
        expectedDenylist.add("BOP");
        expectedDenylist.add("BOOOP");

        localProps.put(ApplicationLoggingForwardingConfig.LOG_LEVEL_DENYLIST, inputDenylist);
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps, ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);

        assertEquals(expectedDenylist, config.getLogLevelDenylist());
    }

    @Test
    public void usesEnvVarForNestedConfig() {
        Map<String, String> envMap = new HashMap<>();
        envMap.put("NEW_RELIC_APPLICATION_LOGGING_FORWARDING_MAX_SAMPLES_STORED", "5000");
        envMap.put("NEW_RELIC_APPLICATION_LOGGING_FORWARDING_LOG_LEVEL_DENYLIST", "do,Si, DO");

        Set<String> expectedDenylist = new HashSet<>();
        expectedDenylist.add("DO");
        expectedDenylist.add("SI");

        SystemPropertyFactory.setSystemPropertyProvider(new SystemPropertyProvider(
                new SaveSystemPropertyProviderRule.TestSystemProps(),
                new SaveSystemPropertyProviderRule.TestEnvironmentFacade(envMap)
        ));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(Collections.emptyMap(),
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertEquals(TEST_MAX_SAMPLES_STORED, config.getMaxSamplesStored());

        assertEquals(expectedDenylist, config.getLogLevelDenylist());
    }

    @Test
    public void usesSysPropForNestedConfig() {
        Properties properties = new Properties();
        properties.put("newrelic.config.application_logging.forwarding.max_samples_stored", "" + TEST_MAX_SAMPLES_STORED);
        properties.put("newrelic.config.application_logging.forwarding.log_level_denylist", "do, RE,  MI, fA,   So");

        Set<String> expectedDenylist = new HashSet<>();
        expectedDenylist.add("DO");
        expectedDenylist.add("RE");
        expectedDenylist.add("MI");
        expectedDenylist.add("FA");
        expectedDenylist.add("SO");

        SystemPropertyFactory.setSystemPropertyProvider(new SystemPropertyProvider(
                new SaveSystemPropertyProviderRule.TestSystemProps(properties),
                new SaveSystemPropertyProviderRule.TestEnvironmentFacade()
        ));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(Collections.emptyMap(),
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertEquals(TEST_MAX_SAMPLES_STORED, config.getMaxSamplesStored());
        assertEquals(expectedDenylist, config.getLogLevelDenylist());
    }

    @Test
    public void testDenylistHandlesEmptyList(){
        Properties properties = new Properties();
        properties.put("newrelic.config.application_logging.forwarding.log_level_denylist", "    ");

        SystemPropertyFactory.setSystemPropertyProvider(new SystemPropertyProvider(
                new SaveSystemPropertyProviderRule.TestSystemProps(properties),
                new SaveSystemPropertyProviderRule.TestEnvironmentFacade()
        ));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(Collections.emptyMap(),
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertEquals(Collections.emptySet(), config.getLogLevelDenylist());
    }

    @Test
    public void getCustomAttributes_returnsEmptyMapByDefault() {
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertTrue(config.getCustomAttributes().isEmpty());
    }

    @Test
    public void getCustomAttributes_returnsConfiguredAttributes() {
        Map<String, Object> customAttributes = new HashMap<>();
        customAttributes.put("env", "prod");
        customAttributes.put("region", "us-east-1");
        localProps.put(ApplicationLoggingForwardingConfig.CUSTOM_ATTRIBUTES, customAttributes);

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);

        Map<String, Object> expected = new HashMap<>();
        expected.put("env", "prod");
        expected.put("region", "us-east-1");
        assertEquals(expected, config.getCustomAttributes());
    }

    @Test
    public void getCustomAttributes_coercesNonStringKeysToStringsAndPreservesValueType() {
        Map<Object, Object> customAttributes = new HashMap<>();
        customAttributes.put(42, "answer");
        localProps.put(ApplicationLoggingForwardingConfig.CUSTOM_ATTRIBUTES, customAttributes);

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);

        assertEquals("answer", config.getCustomAttributes().get("42"));
    }

    @Test
    public void getCustomAttributes_skipsNullKeysAndValues() {
        Map<Object, Object> customAttributes = new HashMap<>();
        customAttributes.put("env", "prod");
        customAttributes.put(null, "shouldBeSkipped");
        customAttributes.put("nullValue", null);
        localProps.put(ApplicationLoggingForwardingConfig.CUSTOM_ATTRIBUTES, customAttributes);

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);

        assertEquals(Collections.singletonMap("env", "prod"), config.getCustomAttributes());
    }

    @Test
    public void getCustomAttributes_returnsEmptyMapWhenHighSecurityEnabled() {
        Map<String, Object> customAttributes = new HashMap<>();
        customAttributes.put("env", "prod");
        localProps.put(ApplicationLoggingForwardingConfig.CUSTOM_ATTRIBUTES, customAttributes);

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, true, false);

        assertTrue(config.getCustomAttributes().isEmpty());
    }

    @Test
    public void getCustomAttributes_returnsUnmodifiableMap() {
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);

        try {
            config.getCustomAttributes().put("env", "prod");
            org.junit.Assert.fail("Expected UnsupportedOperationException");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }

    @Test
    public void captureErrors_defaultsToFalse() {
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertFalse(config.isCaptureErrorsEnabled());
    }

    @Test
    public void captureErrors_enabledWhenConfiguredAndForwardingEnabled() {
        localProps.put(ApplicationLoggingForwardingConfig.CAPTURE_ERRORS, true);
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertTrue(config.isCaptureErrorsEnabled());
    }

    @Test
    public void captureErrors_disabledWhenForwardingDisabled() {
        localProps.put(ApplicationLoggingForwardingConfig.CAPTURE_ERRORS, true);
        localProps.put(ApplicationLoggingForwardingConfig.ENABLED, false);
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertFalse(config.isCaptureErrorsEnabled());
    }

    @Test
    public void captureErrors_disabledInHighSecurity() {
        localProps.put(ApplicationLoggingForwardingConfig.CAPTURE_ERRORS, true);
        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(localProps,
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, true, false);
        assertFalse(config.isCaptureErrorsEnabled());
    }

    @Test
    public void captureErrors_usesEnvVar() {
        Map<String, String> envMap = new HashMap<>();
        envMap.put("NEW_RELIC_APPLICATION_LOGGING_FORWARDING_CAPTURE_ERRORS", "true");
        SystemPropertyFactory.setSystemPropertyProvider(new SystemPropertyProvider(
                new SaveSystemPropertyProviderRule.TestSystemProps(),
                new SaveSystemPropertyProviderRule.TestEnvironmentFacade(envMap)
        ));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(Collections.emptyMap(),
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertTrue(config.isCaptureErrorsEnabled());
    }

    @Test
    public void captureErrors_usesSystemProperty() {
        Properties properties = new Properties();
        properties.put("newrelic.config.application_logging.forwarding.capture_errors", "true");
        SystemPropertyFactory.setSystemPropertyProvider(new SystemPropertyProvider(
                new SaveSystemPropertyProviderRule.TestSystemProps(properties),
                new SaveSystemPropertyProviderRule.TestEnvironmentFacade()
        ));

        ApplicationLoggingForwardingConfig config = new ApplicationLoggingForwardingConfig(Collections.emptyMap(),
                ApplicationLoggingConfigImpl.SYSTEM_PROPERTY_ROOT, false, false);
        assertTrue(config.isCaptureErrorsEnabled());
    }
}
