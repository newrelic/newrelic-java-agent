/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.chat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Covers {@link ChatCompletionRequest}'s null guard directly rather than through the convention of driving a mock through the weave
 * (like ChatCompletionService_InstrumentationTest.java). That path doesn't work in this scenario. The SDK's WithRawResponse.create(params) single arg default
 * method null checks its argument before ever delegating to the two arg override the mock implements, so a null ChatCompletionCreateParams can never actually arrive
 * via the call chain.
 */
public class ChatCompletionRequestTest {

    @Test
    public void nullParams_returnsSafeDefaultsForEveryField() {
        ChatCompletionRequest request = new ChatCompletionRequest(null);

        assertEquals("", request.getModelId());
        assertEquals(0, request.getMaxTokensToSample());
        assertEquals(0f, request.getTemperature(), 0f);
        assertEquals(0, request.getNumberOfRequestMessages());
        assertEquals("", request.getRequestMessage(0));
        assertEquals("", request.getRequestRole(0));
        assertEquals("", request.getInputText(0));
        assertEquals(0, request.getNumberOfInputTextMessages());
    }

    @Test
    public void nullParams_outOfBoundsIndices_returnsEmptyString() {
        ChatCompletionRequest request = new ChatCompletionRequest(null);

        assertEquals("", request.getRequestMessage(-1));
        assertEquals("", request.getRequestMessage(5));
        assertEquals("", request.getRequestRole(-1));
        assertEquals("", request.getRequestRole(5));
    }
}
