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
import com.newrelic.api.agent.Trace;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import llm.models.chat.ChatCompletionInvocation;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class TappedAsyncStreamResponse implements AsyncStreamResponse<ChatCompletionChunk> {

    private final AsyncStreamResponse<ChatCompletionChunk> delegate;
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

    public TappedAsyncStreamResponse(AsyncStreamResponse<ChatCompletionChunk> delegate, Map<String, String> linkingMetadata, Map<String, Object> userAttributes, ChatCompletionCreateParams params, Segment segment, Token token, long startTime, String implementationTitle) {
        this.delegate = delegate;
        this.linkingMetadata = linkingMetadata;
        this.userAttributes = userAttributes;
        this.params = params;
        this.segment = segment;
        this.token = token;
        this.startTime = startTime;
        this.implementationTitle = implementationTitle;
    }

    private boolean finished = false;

    @Override
    @Trace(async = true)
    public void close() {
        try {
            delegate.close();
        } finally {
            finish(Optional.empty());
        }
    }

    private synchronized void finish(Optional<Throwable> error) {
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

    @NotNull
    @Override
    public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler) {
        try {
            delegate.subscribe(wrap(handler));
        } catch (Throwable throwable) {
            finish(Optional.of(throwable));
            throw throwable;
        }
        return this;
    }

    @NotNull
    @Override
    public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler, @NotNull Executor executor) {
        try {
            delegate.subscribe(wrap(handler), executor);
        } catch (Throwable throwable) {
            finish(Optional.of(throwable));
            throw throwable;
        }
        return this;
    }

    @NotNull
    @Override
    public CompletableFuture<Void> onCompleteFuture() {
        return delegate.onCompleteFuture();
    }

    private Handler<ChatCompletionChunk> wrap(Handler<? super ChatCompletionChunk> handler) {
        return new Handler<ChatCompletionChunk>() {

            @Override
            @Trace(async = true)
            public void onComplete(@NotNull Optional<Throwable> error) {
                finish(error);
                handler.onComplete(error);
            }

            @Override
            public void onNext(ChatCompletionChunk chunk) {
                if (!firstEventSeen) {
                    firstEventSeen = true;
                    timeToFirstToken = System.currentTimeMillis() - startTime;
                }
                streamingState.accumulateChunk(chunk);
                handler.onNext(chunk);
            }
        };
    }

    private void markStreamError(Throwable throwable) {
        if (throwable instanceof OpenAIServiceException) {
            streamingState.markStreamError((OpenAIServiceException) throwable);
        } else {
            streamingState.markStreamError(throwable);
        }
    }
}
