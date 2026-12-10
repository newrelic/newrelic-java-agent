/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package io.opentelemetry.sdk.trace;

import com.newrelic.agent.IRPMService;
import io.opentelemetry.api.common.Attributes;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LaunchDarklySpanExporterTest {
    private static final String ENTITY_GUID = "MTIzNDU2fEFQTXxBUFBMSUNBVElPTnw3ODkw";
    private static final String APPLICATION_LINK = "https://rpm.newrelic.com/accounts/123456/applications/7890";

    @Test
    public void entityAttributesCarryTheEntityGuidAndApplicationLink() {
        Attributes attributes = LaunchDarklySpanExporter.entityAttributes(rpmService(ENTITY_GUID, APPLICATION_LINK));

        assertEquals(ENTITY_GUID, attributes.get(LaunchDarklySpanExporter.ENTITY_GUID));
        assertEquals(APPLICATION_LINK, attributes.get(LaunchDarklySpanExporter.ENTITY_URL));
    }

    @Test
    public void entityAttributesLeaveOutValuesTheApplicationDoesNotHaveYet() {
        // Before the application connects, the entity GUID is empty and there is no application link.
        assertTrue(LaunchDarklySpanExporter.entityAttributes(rpmService("", null)).isEmpty());

        Attributes linkOnly = LaunchDarklySpanExporter.entityAttributes(rpmService(null, APPLICATION_LINK));
        assertNull(linkOnly.get(LaunchDarklySpanExporter.ENTITY_GUID));
        assertEquals(APPLICATION_LINK, linkOnly.get(LaunchDarklySpanExporter.ENTITY_URL));
    }

    @Test
    public void entityAttributesAreEmptyForAnUnknownApplication() {
        assertTrue(LaunchDarklySpanExporter.entityAttributes(null).isEmpty());
    }

    private static IRPMService rpmService(String entityGuid, String applicationLink) {
        IRPMService rpmService = mock(IRPMService.class);
        when(rpmService.getEntityGuid()).thenReturn(entityGuid);
        when(rpmService.getApplicationLink()).thenReturn(applicationLink);
        return rpmService;
    }
}
