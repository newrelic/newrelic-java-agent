/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.openai.services.blocking.chat;

import com.openai.core.http.StreamResponse;
import com.openai.models.chat.completions.ChatCompletionChunk;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Stream;

public class StreamResponseMock implements StreamResponse<ChatCompletionChunk> {

    private final List<ChatCompletionChunk> chunks;
    private boolean closed = false;

    public StreamResponseMock(List<ChatCompletionChunk> chunks) {
        this.chunks = chunks;
    }

    @Override
    public void close() {
        closed = true;
    }

    @NotNull
    @Override
    public Stream<ChatCompletionChunk> stream() {
        return chunks.stream();
    }

    public boolean isClosed() {
        return closed;
    }
}
