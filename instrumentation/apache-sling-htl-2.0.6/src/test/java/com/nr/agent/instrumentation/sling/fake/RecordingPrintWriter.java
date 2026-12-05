/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.sling.fake;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records every String handed to it, one entry per write call. */
public class RecordingPrintWriter extends PrintWriter {
    private final List<String> writes = new CopyOnWriteArrayList<>();

    public RecordingPrintWriter() {
        super(new StringWriter());
    }

    @Override
    public void write(String str) {
        writes.add(str);
    }

    public List<String> writes() {
        return writes;
    }
}
