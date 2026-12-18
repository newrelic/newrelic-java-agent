/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.async.chat;

import com.openai.core.http.AsyncStreamResponse;
import com.openai.models.chat.completions.ChatCompletionChunk;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class AsyncStreamResponseMock implements AsyncStreamResponse<ChatCompletionChunk> {

    private final List<ChatCompletionChunk> chunks;
    private boolean closed = false;

    public AsyncStreamResponseMock(List<ChatCompletionChunk> chunks) {
        this.chunks = chunks;
    }

    @Override
    public void close() {
        closed = true;
    }

    @NotNull
    @Override
    public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler) {
        for (ChatCompletionChunk chunk : chunks) {
            handler.onNext(chunk);
        }
        handler.onComplete(Optional.empty());
        return this;
    }

    @NotNull
    @Override
    public AsyncStreamResponse<ChatCompletionChunk> subscribe(@NotNull Handler<? super ChatCompletionChunk> handler, @NotNull Executor executor) {
        return subscribe(handler);
    }

    @NotNull
    @Override
    public CompletableFuture<Void> onCompleteFuture() {
        return CompletableFuture.completedFuture(null);
    }

    public boolean isClosed() {
        return closed;
    }
}
