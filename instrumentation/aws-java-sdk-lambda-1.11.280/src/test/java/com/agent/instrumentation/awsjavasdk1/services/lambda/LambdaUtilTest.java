/*
 *
 *  * Copyright 2024 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.agent.instrumentation.awsjavasdk1.services.lambda;

import com.amazonaws.auth.AWSCredentialsProvider;
import com.amazonaws.regions.Regions;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.CloudApi;
import com.newrelic.agent.bridge.NoOpCloud;
import com.newrelic.api.agent.CloudAccountInfo;
import com.newrelic.api.agent.CloudParameters;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LambdaUtilTest {

    private AWSCredentialsProvider credentialsProvider;

    @Before
    public void before() {
        AgentBridge.cloud = mock(CloudApi.class);
        when(AgentBridge.cloud.getAccountInfo(any(), eq(CloudAccountInfo.AWS_ACCOUNT_ID))).thenReturn("123456789012");
        credentialsProvider = mock(AWSCredentialsProvider.class);
    }

    @After
    public void after() {
        AgentBridge.cloud = NoOpCloud.INSTANCE;
    }

    @Test
    public void testGetCloudParamFunctionName() {
        //For this test, set the acct id to be null (so no arn can be assembled).
        //The platform should still be parsed.
        when(AgentBridge.cloud.getAccountInfo(any(), eq(CloudAccountInfo.AWS_ACCOUNT_ID))).thenReturn(null);

        FunctionRawData functionRawData = data("my-function", null);
        CloudParameters cloudParameters = LambdaUtil.getCloudParameters(functionRawData);
        assertNotNull(cloudParameters);
        assertEquals("aws_lambda", cloudParameters.getPlatform());
        assertNull(cloudParameters.getResourceId());
    }

    @Test
    public void testGetCloudParamPartialArn() {
        FunctionRawData functionRawData = data("123456789012:function:my-function", null);
        CloudParameters cloudParameters = LambdaUtil.getCloudParameters(functionRawData);
        assertNotNull(cloudParameters);
        assertEquals("aws_lambda", cloudParameters.getPlatform());
        assertEquals("arn:aws:lambda:us-east-1:123456789012:function:my-function", cloudParameters.getResourceId());
    }

    @Test
    public void testGetCloudParamArnQualifier() {
        FunctionRawData functionRawData = data("arn:aws:lambda:us-east-1:123456789012:function:my-function", "alias");
        CloudParameters cloudParameters = LambdaUtil.getCloudParameters(functionRawData);
        assertNotNull(cloudParameters);
        assertEquals("aws_lambda", cloudParameters.getPlatform());
        assertEquals("arn:aws:lambda:us-east-1:123456789012:function:my-function:alias", cloudParameters.getResourceId());
    }

    @Test
    public void partitionIsDerivedFromClientRegion() {
        final String function = "my-function";

        //commercial east
        String clientRegion = "us-east-1";
        FunctionProcessedData processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws:lambda:us-east-1:123456789012:function:my-function", processedData.getArn());

        //gov
        clientRegion = "us-gov-west-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-us-gov:lambda:us-gov-west-1:123456789012:function:my-function", processedData.getArn());

        //china
        clientRegion = "cn-north-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-cn:lambda:cn-north-1:123456789012:function:my-function", processedData.getArn());

        //us-iso
        clientRegion = "us-iso-east-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-iso:lambda:us-iso-east-1:123456789012:function:my-function", processedData.getArn());

        //us-isob
        clientRegion = "us-isob-east-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-iso-b:lambda:us-isob-east-1:123456789012:function:my-function", processedData.getArn());

        //us-isof
        clientRegion = "us-isof-south-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-iso-f:lambda:us-isof-south-1:123456789012:function:my-function", processedData.getArn());

        //eu-isoe
        clientRegion = "eu-isoe-west-1";
        processedData = LambdaUtil.processData(data(function, null, clientRegion));
        assertEquals("arn:aws-iso-e:lambda:eu-isoe-west-1:123456789012:function:my-function", processedData.getArn());
    }

    @Test
    public void unknownRegionUsesDefaultPartition() {
        String bogusRegion = "foo-north-1";
        String function = "my-function";
        FunctionProcessedData processedData = LambdaUtil.processData(data(function, null, bogusRegion));

        assertEquals("arn:aws:lambda:foo-north-1:123456789012:function:my-function", processedData.getArn());
    }

    @Test
    public void partitionIsDerivedForPartialArn() {
        //without qualifier
        String functionRef = "123456789012:function:my-function";
        String clientRegion = "us-gov-west-1";
        FunctionProcessedData processedData = LambdaUtil.processData(data(functionRef, null, clientRegion));
        assertEquals("arn:aws-us-gov:lambda:us-gov-west-1:123456789012:function:my-function", processedData.getArn());

        //with qualifier
        processedData = LambdaUtil.processData(data(functionRef, "my-qualifier", clientRegion));
        assertEquals("arn:aws-us-gov:lambda:us-gov-west-1:123456789012:function:my-function:my-qualifier", processedData.getArn());
    }


    @Test
    public void refsPreservePartitionsAndRegions() {
        //If a ref comes with a partition and/or a region already in it, we should preserve that in the assembled arn, instead of
        //falling back to the client. Here, the ref is for an "isob" region, but the client is in the standard commercial "aws" region.
        String functionRef = "arn:aws-iso-b:lambda:us-isob-east-1:123456789012:function:my-function";
        String clientRegion = "us-east-1";
        FunctionProcessedData processedData = LambdaUtil.processData(data(functionRef, null, clientRegion));
        assertEquals("arn:aws-iso-b:lambda:us-isob-east-1:123456789012:function:my-function", processedData.getArn());
    }

    private FunctionRawData data(String functionRef, String qualifier) {
        return data(functionRef, qualifier, Regions.US_EAST_1.getName());
    }

    private FunctionRawData data(String functionRef, String qualifier, String clientRegion) {
        return new FunctionRawData(functionRef, qualifier, clientRegion, this, credentialsProvider);
    }
}