/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package io.opentelemetry.sdk.trace;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.service.ServiceFactory;
import com.newrelic.agent.service.analytics.SpanEventsService;
import com.newrelic.agent.service.analytics.SpanEventsServiceImpl;
import com.newrelic.api.agent.NewRelic;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.sdk.resources.Resource;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

/**
 * State for the LaunchDarkly integration: the tracer provider that the LaunchDarkly observability plugin owns, and
 * which New Relic tracers came from OpenTelemetry spans.
 * <p>
 * The plugin builds its own {@code SdkTracerProvider}. It is recognized by the {@code telemetry.distro.name} resource
 * attribute that the plugin sets, so this module never references LaunchDarkly classes. The {@code highlight.project_id}
 * resource attribute would also identify it, but it holds the customer's SDK key.
 */
final class LaunchDarklyIntegration {
    static final String ENABLED_CONFIG = "launch_darkly_integration.enabled";
    static final AttributeKey<String> TELEMETRY_DISTRO_NAME = AttributeKey.stringKey("telemetry.distro.name");
    static final String LAUNCH_DARKLY_DISTRO_NAME = "com.launchdarkly.observability";

    private static final AtomicReference<TracerSharedState> LAUNCH_DARKLY_PROVIDER = new AtomicReference<>();
    // Weak keys compare by identity, and entries go away with the tracer once its transaction is gone.
    private static final Map<Object, Boolean> OPEN_TELEMETRY_TRACERS = AgentBridge.collectionFactory.createConcurrentWeakKeyedMap();

    private LaunchDarklyIntegration() {
    }

    static boolean isEnabled() {
        return NewRelic.getAgent().getConfig().getValue(ENABLED_CONFIG, false);
    }

    /**
     * Called whenever a tracer is built from an {@code SdkTracerProvider}. The first provider that belongs to the
     * LaunchDarkly plugin becomes the export target, and New Relic spans start being exported to it.
     */
    static void onTracerBuilder(TracerSharedState sharedState) {
        if (LAUNCH_DARKLY_PROVIDER.get() != null || sharedState == null || !isLaunchDarklyResource(sharedState.getResource()) || !isEnabled()) {
            return;
        }
        SpanEventsService spanEventsService = ServiceFactory.getSpanEventService();
        if (!(spanEventsService instanceof SpanEventsServiceImpl)) {
            AgentBridge.getAgent().getLogger().log(Level.WARNING,
                    "LaunchDarkly integration: New Relic spans can't be exported to the LaunchDarkly observability plugin because the span events"
                            + " service is unavailable ({0}). Check that the agent started normally.", spanEventsService);
            return;
        }
        if (LAUNCH_DARKLY_PROVIDER.compareAndSet(null, sharedState)) {
            ServiceFactory.getTransactionService().addTransactionListener(
                    new LaunchDarklySpanExporter(sharedState, ((SpanEventsServiceImpl) spanEventsService).getTracerToSpanEvent()));
            NewRelic.incrementCounter("Supportability/Java/LaunchDarkly/enabled");
            AgentBridge.getAgent().getLogger().log(Level.INFO,
                    "LaunchDarkly integration: found the LaunchDarkly observability plugin's tracer provider. New Relic spans will be exported to it.");
        }
    }

    static boolean isLaunchDarklyResource(Resource resource) {
        return resource != null && LAUNCH_DARKLY_DISTRO_NAME.equals(resource.getAttribute(TELEMETRY_DISTRO_NAME));
    }

    /**
     * Whether spans on this resource's provider go to LaunchDarkly. Those spans are always marked sampled: the plugin's
     * {@code BatchSpanProcessor} drops unsampled spans, and LaunchDarkly applies its own sampling at export.
     */
    static boolean isExportedToLaunchDarkly(Resource resource) {
        TracerSharedState provider = LAUNCH_DARKLY_PROVIDER.get();
        return provider != null && provider.getResource() == resource;
    }

    /**
     * Records that this tracer was created for an OpenTelemetry span. Those spans reach the plugin through the bridge
     * when they end, so they must not be exported again. Only tracked once the plugin's provider is known.
     */
    static void markOpenTelemetryTracer(Object tracer) {
        if (tracer != null && LAUNCH_DARKLY_PROVIDER.get() != null) {
            OPEN_TELEMETRY_TRACERS.put(tracer, Boolean.TRUE);
        }
    }

    static boolean isOpenTelemetryTracer(Object tracer) {
        return tracer != null && OPEN_TELEMETRY_TRACERS.containsKey(tracer);
    }
}
