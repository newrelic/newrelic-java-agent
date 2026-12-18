/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.utilization;

import com.newrelic.agent.AgentHelper;
import com.newrelic.agent.MockConfigService;
import com.newrelic.agent.MockServiceManager;
import com.newrelic.agent.ThreadService;
import com.newrelic.agent.config.AgentConfig;
import com.newrelic.agent.config.UtilizationDataConfig;
import com.newrelic.agent.service.ServiceFactory;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runs the cross agent tests in utilization_vendor_specific/ecs.json, which cover how the docker id is chosen
 * when both a cgroup id and an ECS task metadata id are available.
 */
public class UtilizationEcsCrossAgentTest {
    private static final String ECS_TESTS_FILE = "ecs.json";
    private static final String DOCKER_ID_KEY = "DockerId";

    private AgentConfig config;

    @Before
    public void before() {
        MockServiceManager mockServiceManager = new MockServiceManager();
        config = mock(AgentConfig.class);
        MockConfigService configService = new MockConfigService(null);
        configService.setAgentConfig(config);
        ServiceFactory.setServiceManager(mockServiceManager);
        mockServiceManager.setConfigService(configService);
        mockServiceManager.setThreadService(mock(ThreadService.class));

        // Do not make any vendor calls. The ids under test are supplied by the test case.
        when(config.getValue(UtilizationService.DETECT_AZURE_KEY, true)).thenReturn(false);
        when(config.getValue(UtilizationService.DETECT_GOOGLE_CLOUD_PROVIDER_KEY, true)).thenReturn(false);
        when(config.getValue(UtilizationService.DETECT_PIVOTAL_CLOUD_FOUNDRY_KEY, true)).thenReturn(false);
        when(config.getValue(UtilizationService.DETECT_KUBERNETES_KEY, true)).thenReturn(false);
        when(config.getUtilizationDataConfig()).thenReturn(mock(UtilizationDataConfig.class));
    }

    @Test
    public void testEcsDockerIdCrossAgentTests() throws Exception {
        JSONArray tests = readTests(findEcsTestsFile());
        Assert.assertFalse("No tests found in " + ECS_TESTS_FILE, tests.isEmpty());

        for (Object test : tests) {
            runTest((JSONObject) test);
        }
    }

    private void runTest(JSONObject test) {
        String testName = (String) test.get("testname");
        Map<String, Object> testConfig = (Map<String, Object>) test.get("config");
        boolean detectDocker = (Boolean) testConfig.get(UtilizationService.DETECT_DOCKER_KEY);
        boolean detectAws = (Boolean) testConfig.get(UtilizationService.DETECT_AWS_KEY);
        when(config.getValue(UtilizationService.DETECT_DOCKER_KEY, true)).thenReturn(detectDocker);
        when(config.getValue(UtilizationService.DETECT_AWS_KEY, true)).thenReturn(detectAws);

        final String cgroupId = (String) test.get("input_cgroup_docker_id");
        final String ecsId = getEcsMetadataDockerId(test);
        // The ids are read in the constructor, so they have to be overridden rather than stubbed on a spy.
        UtilizationService service = new UtilizationService() {
            @Override
            String getDockerContainerId() {
                return cgroupId;
            }

            @Override
            String getEcsFargateDockerContainerId() {
                return ecsId;
            }
        };

        Map<String, Object> expectedVendors = (Map<String, Object>) test.get("expected_vendors_hash");
        Map<String, Object> actualVendors = (Map<String, Object>) service.utilizationData.map().get("vendors");
        for (String vendor : new String[] { "docker", "ecs" }) {
            Assert.assertEquals("cross agent test '" + testName + "' failed for vendor " + vendor,
                    vendorEntry(expectedVendors, vendor), vendorEntry(actualVendors, vendor));
        }
    }

    // The response of the ECS task metadata endpoint, which is the only entry in "uri".
    private static String getEcsMetadataDockerId(JSONObject test) {
        Map<String, Object> uris = (Map<String, Object>) test.get("uri");
        for (Object endpoint : uris.values()) {
            Map<String, Object> response = (Map<String, Object>) ((Map<String, Object>) endpoint).get("response");
            return (String) response.get(DOCKER_ID_KEY);
        }
        return null;
    }

    private static Map<String, ?> vendorEntry(Map<String, Object> vendors, String vendor) {
        return vendors == null ? null : (Map<String, ?>) vendors.get(vendor);
    }

    private static File findEcsTestsFile() {
        List<File> files = AgentHelper.getFiles("com/newrelic/agent/cross_agent_tests/utilization_vendor_specific/");
        for (File file : files) {
            if (ECS_TESTS_FILE.equals(file.getName())) {
                return file;
            }
        }
        Assert.fail("Could not find " + ECS_TESTS_FILE + " in the utilization_vendor_specific cross agent tests.");
        return null;
    }

    private static JSONArray readTests(File file) throws Exception {
        try (Reader reader = new FileReader(file)) {
            return (JSONArray) new JSONParser().parse(reader);
        }
    }
}
