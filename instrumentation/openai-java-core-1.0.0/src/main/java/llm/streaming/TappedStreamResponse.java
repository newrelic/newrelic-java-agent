/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.streaming;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.Segment;
import com.newrelic.api.agent.Token;
import com.openai.core.http.Headers;
import com.openai.core.http.StreamResponse;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import llm.models.chat.ChatCompletionInvocation;
import org.jetbrains.annotations.NotNull;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public class TappedStreamResponse implements StreamResponse<ChatCompletionChunk> {

    private final StreamResponse<ChatCompletionChunk> delegate;
    private final StreamingState streamingState = new StreamingState();
    private final Map<String, String> linkingMetadata;
    private final Map<String, Object> userAttributes;
    private final ChatCompletionCreateParams params;
    private final Segment segment;
    private final Token token;
    private final long startTime;
    private final String implementationTitle;

    private boolean firstEventSeen = false;
    private long timeToFirstToken = 0;
    private boolean finished = false;

    public TappedStreamResponse(StreamResponse<ChatCompletionChunk> delegate, Map<String, String> linkingMetadata, Map<String, Object> userAttributes, ChatCompletionCreateParams params, Segment segment, Token token, long startTime, String implementationTitle, Headers responseHeaders, String httpRequestId) {
        this.delegate = delegate;
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.params = params;
        this.segment = segment;
        this.token = token;
        this.startTime = startTime;
        this.implementationTitle = implementationTitle;
        streamingState.applyHttpResponse(responseHeaders, httpRequestId);
    }

    @Override
    public void close() {
        try {
            delegate.close();
        } finally {
            finish(Optional.empty());
        }
    }

    @NotNull
    @Override
    public Stream<ChatCompletionChunk> stream() {
        Iterator<ChatCompletionChunk> delegateIterator = delegate.stream().iterator();
        Iterator<ChatCompletionChunk> tappedIterator = new Iterator<ChatCompletionChunk>() {

            @Override
            public boolean hasNext() {
                boolean hasNext;

                try {
                    hasNext = delegateIterator.hasNext();
                } catch (Throwable throwable) {
                    finish(Optional.of(throwable));
                    throw throwable;
                }

                if (!hasNext) {
                    finish(Optional.empty());
                }
                return hasNext;
            }

            @Override
            public ChatCompletionChunk next() {
                ChatCompletionChunk chunk;

                try {
                    chunk =  delegateIterator.next();
                } catch (Throwable throwable) {
                    finish(Optional.of(throwable));
                    throw throwable;
                }

                if (!firstEventSeen) {
                    firstEventSeen = true;
                    timeToFirstToken = System.currentTimeMillis() - startTime;
                }
                streamingState.accumulateChunk(chunk);
                return chunk;
            }
        };
        return StreamSupport.stream(Spliterators.spliteratorUnknownSize(tappedIterator, Spliterator.ORDERED), false)
                .onClose(() -> finish(Optional.empty()));
    }

    private void finish(Optional<Throwable> error) {
        if (finished) {
            return;
        }
        finished = true;

        try {
            if (error.isPresent()) {
                markStreamError(error.get());
            }
            ChatCompletionInvocation invocation = new ChatCompletionInvocation(linkingMetadata, userAttributes, params, streamingState);
            invocation.recordLlmEventsAsync(startTime, token, (int) timeToFirstToken);
        } catch (Throwable throwable) {
            AgentBridge.instrumentation.noticeInstrumentationError(throwable, implementationTitle);
        } finally {
            if (segment != null) {
                segment.endAsync();
            }
        }
    }

    private void markStreamError(Throwable throwable) {
        if (throwable instanceof OpenAIServiceException) {
            streamingState.markStreamError((OpenAIServiceException) throwable);
        } else {
            streamingState.markStreamError(throwable);
        }
    }
}
