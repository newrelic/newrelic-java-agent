/*
 *
 *  * Copyright 2022 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.newrelic.agent.bridge.logging;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.api.agent.NewRelic;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Locale;

public class AppLoggingUtils {
    public static final int DEFAULT_NUM_OF_LOG_EVENT_ATTRIBUTES = 11;
    // Log message attributes
    public static final LogAttributeKey INSTRUMENTATION = new LogAttributeKey("instrumentation", LogAttributeType.AGENT);
    public static final LogAttributeKey MESSAGE = new LogAttributeKey("message", LogAttributeType.AGENT);
    public static final LogAttributeKey TIMESTAMP = new LogAttributeKey("timestamp", LogAttributeType.AGENT);
    public static final LogAttributeKey LEVEL = new LogAttributeKey("level", LogAttributeType.AGENT);
    public static final LogAttributeKey ERROR_MESSAGE = new LogAttributeKey("error.message", LogAttributeType.AGENT);
    public static final LogAttributeKey ERROR_CLASS = new LogAttributeKey("error.class", LogAttributeType.AGENT);
    public static final LogAttributeKey ERROR_STACK = new LogAttributeKey("error.stack", LogAttributeType.AGENT);
    public static final LogAttributeKey THREAD_NAME = new LogAttributeKey("thread.name", LogAttributeType.AGENT);
    public static final LogAttributeKey THREAD_ID = new LogAttributeKey("thread.id", LogAttributeType.AGENT);
    public static final LogAttributeKey LOGGER_NAME = new LogAttributeKey("logger.name", LogAttributeType.AGENT);
    public static final LogAttributeKey LOGGER_FQCN = new LogAttributeKey("logger.fqcn", LogAttributeType.AGENT);
    public static final String UNKNOWN = "UNKNOWN";
    // Linking metadata attributes used in blob
    public static final String BLOB_PREFIX = "NR-LINKING";
    public static final String BLOB_DELIMITER = "|";
    public static final String TRACE_ID = "trace.id";
    public static final String HOSTNAME = "hostname";
    public static final String ENTITY_GUID = "entity.guid";
    public static final String ENTITY_NAME = "entity.name";
    public static final String SPAN_ID = "span.id";
    // Kubernetes metadata injection attributes used in blob (see https://github.com/newrelic/k8s-metadata-injection)
    public static final String K8S_CLUSTER_NAME = "k8s.clusterName";
    public static final String K8S_NAMESPACE_NAME = "k8s.namespaceName";
    public static final String K8S_POD_NAME = "k8s.podName";
    public static final String K8S_NODE_NAME = "k8s.nodeName";
    public static final String K8S_DEPLOYMENT_NAME = "k8s.deploymentName";
    public static final String K8S_REPLICASET_NAME = "k8s.replicasetName";
    public static final String K8S_CONTAINER_NAME = "k8s.containerName";
    public static final String K8S_CONTAINER_IMAGE_NAME = "k8s.containerImageName";
    // Log attribute prefixes
    public static final String CONTEXT_DATA_ATTRIBUTE_PREFIX = "context.";
    // Enabled defaults
    private static final boolean APP_LOGGING_DEFAULT_ENABLED = true;
    private static final boolean APP_LOGGING_METRICS_DEFAULT_ENABLED = true;
    private static final boolean APP_LOGGING_FORWARDING_DEFAULT_ENABLED = true;
    private static final boolean APP_LOGGING_LOCAL_DECORATING_DEFAULT_ENABLED = false;
    private static final boolean APP_LOGGING_FORWARDING_CONTEXT_DATA_DEFAULT_ENABLED = false;
    private static final boolean APP_LOGGING_REPORT_EMPTY_LOG_MESSAGES_DEFAULT = true;
    private static final boolean APP_LOGGING_PREFIX_CONTEXT_ATTRS_DEFAULT = true;
    private static final boolean APP_LOGGING_FORWARDING_CAPTURE_ERRORS_DEFAULT = false;

    /**
     * Gets a String representing the agent linking metadata in blob format:
     * NR-LINKING|entity.guid|hostname|trace.id|span.id|entity.name|
     *
     * @return agent linking metadata string blob
     */
    public static String getLinkingMetadataBlob() {
        return constructLinkingMetadataBlob(AgentBridge.getAgent().getLogLinkingMetadata());
    }

    /**
     * Gets a String representing the agent linking metadata in blob format:
     * NR-LINKING|entity.guid|hostname|trace.id|span.id|entity.name|
     *
     * @param agentLinkingMetadata map of linking metadata
     * @return agent linking metadata string blob
     */
    public static String getLinkingMetadataBlobFromMap(Map<String, String> agentLinkingMetadata) {
        return constructLinkingMetadataBlob(agentLinkingMetadata);
    }

    /**
     * Constructs a String representing the agent linking metadata in blob format:
     * NR-LINKING|entity.guid|hostname|trace.id|span.id|entity.name|
     *
     * @param agentLinkingMetadata map of linking metadata
     * @return agent linking metadata string blob
     */
    private static String constructLinkingMetadataBlob(Map<String, String> agentLinkingMetadata) {
        StringBuilder blob = new StringBuilder();
        blob.append(" ").append(BLOB_PREFIX).append(BLOB_DELIMITER);

        if (agentLinkingMetadata != null && !agentLinkingMetadata.isEmpty()) {
            appendAttributeToBlob(agentLinkingMetadata.get(ENTITY_GUID), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(HOSTNAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(TRACE_ID), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(SPAN_ID), blob);
            appendAttributeToBlob(urlEncode(agentLinkingMetadata.get(ENTITY_NAME)), blob);
            appendKubernetesAttributesToBlob(agentLinkingMetadata, blob);
        }
        return blob.toString();
    }

    /**
     * Appends Kubernetes metadata injection attributes to the blob, but only when at least one is present.
     * This keeps the blob's shape unchanged for users not running in Kubernetes.
     *
     * @param agentLinkingMetadata map of linking metadata
     * @param blob blob StringBuilder to append to
     */
    private static void appendKubernetesAttributesToBlob(Map<String, String> agentLinkingMetadata, StringBuilder blob) {
        if (agentLinkingMetadata.containsKey(K8S_CLUSTER_NAME) || agentLinkingMetadata.containsKey(K8S_NAMESPACE_NAME)
                || agentLinkingMetadata.containsKey(K8S_POD_NAME) || agentLinkingMetadata.containsKey(K8S_NODE_NAME)
                || agentLinkingMetadata.containsKey(K8S_DEPLOYMENT_NAME) || agentLinkingMetadata.containsKey(K8S_REPLICASET_NAME)
                || agentLinkingMetadata.containsKey(K8S_CONTAINER_NAME) || agentLinkingMetadata.containsKey(K8S_CONTAINER_IMAGE_NAME)) {
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_CLUSTER_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_NAMESPACE_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_POD_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_NODE_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_DEPLOYMENT_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_REPLICASET_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_CONTAINER_NAME), blob);
            appendAttributeToBlob(agentLinkingMetadata.get(K8S_CONTAINER_IMAGE_NAME), blob);
        }
    }

    private static void appendAttributeToBlob(String attribute, StringBuilder blob) {
        if (attribute != null && !attribute.isEmpty()) {
            blob.append(attribute);
        }
        blob.append(BLOB_DELIMITER);
    }

    /**
     * URL encode a String value.
     *
     * @param value String to encode
     * @return URL encoded String
     */
    public static String urlEncode(String value) {
        try {
            if (value != null) {
                value = URLEncoder.encode(value, StandardCharsets.UTF_8.toString());
            }
        } catch (UnsupportedEncodingException e) {
            NewRelic.getAgent()
                    .getLogger()
                    .log(java.util.logging.Level.WARNING, "Unable to URL encode entity.name for application_logging.local_decorating", e);
        }
        return value;
    }

    /**
     * Check if all application_logging features are enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isApplicationLoggingEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.enabled", APP_LOGGING_DEFAULT_ENABLED);
    }

    /**
     * Check if the application_logging metrics feature is enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isApplicationLoggingMetricsEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.metrics.enabled", APP_LOGGING_METRICS_DEFAULT_ENABLED);
    }

    /**
     * Check if the application_logging forwarding feature is enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isApplicationLoggingForwardingEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.enabled", APP_LOGGING_FORWARDING_DEFAULT_ENABLED);
    }

    /**
     * Check if the application_logging local_decorating feature is enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isApplicationLoggingLocalDecoratingEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.local_decorating.enabled", APP_LOGGING_LOCAL_DECORATING_DEFAULT_ENABLED);
    }

    /**
     * Check if the application_logging feature to send empty log messages is enabled.
     * Note: This is only used if there is context data available for that log event.
     * @return
     */
    public static boolean isReportEmptyLogMessages() {
        return isAppLoggingContextDataEnabled() &&
                NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.report_empty_log_messages",
                        APP_LOGGING_REPORT_EMPTY_LOG_MESSAGES_DEFAULT);
    }

    public static boolean isPrefixContextAttrs() {
        return isAppLoggingContextDataEnabled() &&
                NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.prefix_context_attrs",
                        APP_LOGGING_PREFIX_CONTEXT_ATTRS_DEFAULT);
    }

    /**
     * Check if the application_logging forwarding context_data feature is enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isAppLoggingContextDataEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.context_data.enabled",
                APP_LOGGING_FORWARDING_CONTEXT_DATA_DEFAULT_ENABLED);
    }

    /**
     * Check if the application_logging forwarding capture_errors feature is enabled.
     *
     * @return true if enabled, else false
     */
    public static boolean isApplicationLoggingCaptureErrorsEnabled() {
        return NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.capture_errors",
                APP_LOGGING_FORWARDING_CAPTURE_ERRORS_DEFAULT);
    }

    /**
     * Report an ERROR-level log as an error, as if it had been passed to the noticeError API with expected=false.
     * Does nothing unless application_logging.forwarding.capture_errors is true, the level is ERROR, FATAL, CRITICAL
     * (or SEVERE, the java.util.logging equivalent) and the level is not in application_logging.forwarding.log_level_denylist.
     * If a throwable is present it is reported, otherwise the log message is reported.
     * Callers are responsible for checking that application logging and log forwarding are enabled.
     *
     * @param levelName name of the level the message was logged at
     * @param message formatted log message, may be null
     * @param throwable exception passed to the log call, may be null
     */
    public static void reportLoggedErrorIfEnabled(String levelName, String message, Throwable throwable) {
        if (levelName == null || !isErrorLevel(levelName) || !isApplicationLoggingCaptureErrorsEnabled()
                || isLogLevelDenied(levelName)) {
            return;
        }
        if (throwable != null) {
            NewRelic.noticeError(throwable);
        } else if (message != null && !message.isEmpty()) {
            NewRelic.noticeError(message);
        }
    }

    private static boolean isErrorLevel(String levelName) {
        // Strip numeric suffix of finer grained levels such as OpenTelemetry's ERROR2 or FATAL4
        String level = levelName.trim().toUpperCase(Locale.ROOT).replaceAll("\\d+$", "");
        return "ERROR".equals(level) || "FATAL".equals(level) || "CRITICAL".equals(level) || "SEVERE".equals(level);
    }

    private static boolean isLogLevelDenied(String levelName) {
        String denylist = NewRelic.getAgent().getConfig().getValue("application_logging.forwarding.log_level_denylist", "");
        if (denylist == null || denylist.isEmpty()) {
            return false;
        }
        String level = levelName.trim().toUpperCase(Locale.ROOT);
        for (String denied : denylist.split(",")) {
            if (level.equals(denied.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
