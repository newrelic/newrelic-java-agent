/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.embeddings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Covers {@link EmbeddingRequest}'s null guard directly rather than through the convention of driving a mock through the weave
 * (like EmbeddingService_InstrumentationTest.java). That path doesn't work in this scenario. The SDK's WithRawResponse.create(params) single arg default
 * method null checks its argument before ever delegating to the two arg override the mock implements, so a null EmbeddingCreateParams can never actually arrive
 * via the call chain.
 */
public class EmbeddingRequestTest {

    @Test
    public void nullParams_returnsSafeDefaultsForEveryField() {
        EmbeddingRequest request = new EmbeddingRequest(null);

        assertEquals("", request.getModelId());
        assertEquals(0, request.getMaxTokensToSample());
        assertEquals(0f, request.getTemperature(), 0f);
        assertEquals("", request.getRequestMessage(0));
        assertEquals("", request.getRequestRole(0));
        assertEquals(0, request.getNumberOfRequestMessages());
        assertEquals("", request.getInputText(0));
        assertEquals(0, request.getNumberOfInputTextMessages());
    }

    @Test
    public void nullParams_outOfBoundsInputTextIndex_returnsEmptyString() {
        EmbeddingRequest request = new EmbeddingRequest(null);

        assertEquals("", request.getInputText(-1));
        assertEquals("", request.getInputText(5));
    }
}
