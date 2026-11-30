/*
 *
 *  * Copyright 2025 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.serverless;

import com.newrelic.agent.Agent;
import com.newrelic.agent.bridge.ServerlessApi;
import com.newrelic.agent.service.ServiceFactory;
import com.newrelic.agent.trace.TransactionGuidFactory;

import java.util.logging.Level;

/**
 * Implementation of ServerlessApi that stores serverless metadata for serverless mode.
 * This class acts as a bridge between serverless instrumentation and the core agent,
 * storing metadata that will be included in the serverless payload envelope.
 */
public class ServerlessApiImpl implements ServerlessApi {

    @Override
    public void setArn(String arnValue) {
        ServiceFactory.getServiceManager().getServerlessService().setArn(arnValue);
    }

    @Override
    public void setFunctionVersion(String version) {
        ServiceFactory.getServiceManager().getServerlessService().setFunctionVersion(version);
    }

    @Override
    public String getArn() {
        return ServiceFactory.getServiceManager().getServerlessService().getArn();
    }

    @Override
    public String getFunctionVersion() {
        return ServiceFactory.getServiceManager().getServerlessService().getFunctionVersion();
    }

    @Override
    public boolean isApmLambdaModeEnabled() {
        return ServiceFactory.getServiceManager().getServerlessService().isApmLambdaModeEnabled();
    }

    @Override
    public void afterSnapStartRestore() {
        // An exception reaching the Lambda runtime fails the restored environment, so it stops here
        try {
            TransactionGuidFactory.resetSalt();
            Agent.LOG.info("AWS Lambda SnapStart restore detected, reset the trace and span ID salt");
        } catch (RuntimeException e) {
            Agent.LOG.log(Level.WARNING, e, "Unable to reset the trace and span ID salt after an AWS Lambda SnapStart restore. " +
                    "Trace and span IDs may repeat across restored environments. Please report this to New Relic support.");
        }
    }
}
