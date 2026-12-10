/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.streaming;

import com.newrelic.agent.introspec.Event;
import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.api.agent.NewRelic;
import com.newrelic.api.agent.Segment;
import com.newrelic.api.agent.Token;
import com.newrelic.api.agent.Trace;
import com.openai.core.http.Headers;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIIoException;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.services.blocking.chat.StreamResponseMock;
import org.jetbrains.annotations.NotNull;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static com.openai.services.blocking.chat.ChatCompletionServiceMock.MODEL;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_ID;
import static com.openai.services.blocking.chat.ChatCompletionServiceMock.REQUEST_CONTENT;
import static com.openai.services.blocking.chat.ChatCompletionTestUtil.chatCompletionChunkEvents;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_MESSAGE;
import static llm.events.LlmEvent.LLM_CHAT_COMPLETION_SUMMARY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = {"com.openai.services.blocking.chat"}, configName = "llm_enabled.yml")
public class TappedStreamResponseTest {

    private final Introspector introspector = InstrumentationTestRunner.getIntrospector();

    @Before
    public void setup() {
        introspector.clear();
    }


    @Test
    public void testFinishTriggeredByNaturalExhaustionWithoutClose() {
        StreamResponseMock delegate = new StreamResponseMock(chatCompletionChunkEvents());
        TappedStreamResponse tappedStreamResponse = buildTappedStreamResponse(delegate);

        List<ChatCompletionChunk> chunks = tappedStreamResponse.stream().collect(Collectors.toList());
        assertEquals(5, chunks.size());
        assertFalse("natural exhaustion shouldn't propagate to the underlying delegates close()", delegate.isClosed());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

    }

    @Test
    public void testFinishTriggeredByClosingDerivedStreamDirectly() {
        StreamResponseMock delegate = new StreamResponseMock(chatCompletionChunkEvents());
        TappedStreamResponse tappedStreamResponse = buildTappedStreamResponse(delegate);

        Stream<ChatCompletionChunk> stream = tappedStreamResponse.stream();
        stream.close();

        assertFalse("closing the derived stream shouldn't propagate to the underlying delegate's close()", delegate.isClosed());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());

        Event message = introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).iterator().next();
        assertEquals(false, message.getAttributes().get("is_response"));
    }

    @Test
    public void testFinishIsIdempotentAcrossMultipleTriggers() {
        StreamResponseMock delegate = new StreamResponseMock(chatCompletionChunkEvents());
        TappedStreamResponse tappedStreamResponse = buildTappedStreamResponse(delegate);

        tappedStreamResponse.stream().collect(Collectors.toList());
        tappedStreamResponse.close();

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Test
    public void testMidStreamFailureRecordsErrorAndStillFinishes() {
        StreamResponse<ChatCompletionChunk> delegate = buildMidStreamFailureDelegate();
        TappedStreamResponse tappedStreamResponse = buildTappedStreamResponse(delegate);

        try {
            tappedStreamResponse.stream().collect(Collectors.toList());
            fail("mid-stream failure should propagate to the caller");
        } catch (OpenAIException expected) {}

        assertEquals(1, introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).size());
        Event summary = introspector.getCustomEvents(LLM_CHAT_COMPLETION_SUMMARY).iterator().next();
        assertEquals(true, summary.getAttributes().get("error"));
        assertEquals(2, introspector.getCustomEvents(LLM_CHAT_COMPLETION_MESSAGE).size());
    }

    @Trace(dispatcher = true)
    private TappedStreamResponse buildTappedStreamResponse(StreamResponse<ChatCompletionChunk> delegate) {
        Segment segment = NewRelic.getAgent().getTransaction().startSegment("test-segment");
        Token token = NewRelic.getAgent().getTransaction().getToken();

        return new TappedStreamResponse(delegate, Collections.emptyMap(), new HashMap<>(), buildParams(), segment, token, System.currentTimeMillis(), "test-impl",
                Headers.builder().build(), REQUEST_ID);
    }

    private StreamResponse<ChatCompletionChunk> buildMidStreamFailureDelegate() {
        Iterator<ChatCompletionChunk> source = chatCompletionChunkEvents().iterator();

        return new StreamResponse<ChatCompletionChunk>() {
            private int delivered = 0;

            @NotNull
            @Override
            public Stream<ChatCompletionChunk> stream() {
                Iterator<ChatCompletionChunk> throwingIterator = new Iterator<ChatCompletionChunk>() {
                    @Override
                    public boolean hasNext() {
                        return true;
                    }

                    @Override
                    public ChatCompletionChunk next() {
                        if (delivered == 2) {
                            throw new OpenAIIoException("Connection reset mid-stream", null);
                        }
                        delivered++;
                        return source.next();
                    }
                };
                return StreamSupport.stream(Spliterators.spliteratorUnknownSize(throwingIterator, Spliterator.ORDERED), false);
            }

            @Override
            public void close() {

            }
        };
    }

    private ChatCompletionCreateParams buildParams() {
        return ChatCompletionCreateParams.builder()
                .model(MODEL)
                .addUserMessage(REQUEST_CONTENT)
                .build();
    }

}
