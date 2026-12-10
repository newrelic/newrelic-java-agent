/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.streaming;

import com.newrelic.agent.introspec.ErrorEvent;
import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.services.async.chat.AsyncStreamResponseMock;
import org.jetbrains.annotations.NotNull;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionTestUtil.chatCompletionChunkEvents;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_enabled.yml")
public class TappedAsyncStreamResponseTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void setup() {
        introspector.clear();
    }

    @Test
    public void testCloseWithoutSubscribingStillCleansUp() {
        AsyncStreamResponseMock delegate = new AsyncStreamResponseMock(chatCompletionChunkEvents());
        TappedAsyncStreamResponse tappedAsyncStreamResponse = buildTappedAsyncStreamResponse(delegate);

        tappedAsyncStreamResponse.close();

        assertTrue("close() must still close the underlying delegate even when never subscribed", delegate.isClosed());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());

        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        assertEquals(false, message.getAttributes().get("is_response"));
    }

    @Test
    public void testSubscribeThrowingSynchronouslyStillCleansUp() {
        AsyncStreamResponse<ChatCompletionChunk> throwingDelegate = buildThrowingDelegate();
        TappedAsyncStreamResponse tappedAsyncStreamResponse = buildTappedAsyncStreamResponse(throwingDelegate);

        try {
            tappedAsyncStreamResponse.subscribe(noOpHandler());
            fail("subscribe() should rethrow the synchronous failure");
        } catch (RuntimeException expected) {}

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
        ErrorEvent errorEvent = introspector.getErrorEvents().iterator().next();
        Map<String, Object> attributes = errorEvent.getAttributes();
        assertEquals(0, attributes.get("http.statusCode"));
        assertFalse("generic Throwable path never populates error.code", attributes.containsKey("error.code"));
        assertFalse("generic Throwable path never populates error.code",  attributes.containsKey("error.param"));
    }

    @Test
    public void testCloseAfterOnCompleteDoesNotDoubleRecord() {
        AsyncStreamResponseMock delegate = new AsyncStreamResponseMock(chatCompletionChunkEvents());
        TappedAsyncStreamResponse tappedAsyncStreamResponse = buildTappedAsyncStreamResponse(delegate);

        tappedAsyncStreamResponse.subscribe(noOpHandler());
        tappedAsyncStreamResponse.close();

        assertTrue("close() must still close the underlying delegate",  delegate.isClosed());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    private AsyncStreamResponse.Handler<ChatCompletionChunk> noOpHandler() {
        return new  AsyncStreamResponse.Handler<ChatCompletionChunk>() {
            @Override
            public void onNext(ChatCompletionChunk chatCompletionChunk) {}
        };
    }

    private AsyncStreamResponse<ChatCompletionChunk> buildThrowingDelegate() {
        return new AsyncStreamResponse<ChatCompletionChunk>() {
            @NotNull
            @Override
            public CompletableFuture<Void> onCompleteFuture() {
                return CompletableFuture.completedFuture(null);
            }

            @NotNull
            @Override
            public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler, @NotNull Executor executor) {
                throw new RuntimeException("simulated subscribe failure");
            }

            @NotNull
            @Override
            public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler) {
                throw new RuntimeException("simulated subscribe failure");
            }

            @Override
            public void close() {}
        };
    }

    @Trace(dispatcher = true)
    private TappedAsyncStreamResponse buildTappedAsyncStreamResponse(AsyncStreamResponse<ChatCompletionChunk> delegate) {
        Segment segment = NewRelic.getAgent().getTransaction().startSegment("test-segment");
        Token token = NewRelic.getAgent().getTransaction().getToken();

        return new TappedAsyncStreamResponse(delegate, Collections.emptyMap(), new HashMap<>(), buildParams(), segment, token, System.currentTimeMillis(), "test-impl");
    }

    private ChatCompletionCreateParams buildParams() {
        return ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
    }
}
