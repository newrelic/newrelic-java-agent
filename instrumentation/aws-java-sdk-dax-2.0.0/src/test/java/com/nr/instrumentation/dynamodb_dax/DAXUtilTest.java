/*
 *
 *  * Copyright 2024 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.nr.instrumentation.dynamodb_dax;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.CloudApi;
import com.newrelic.api.agent.CloudAccountInfo;
import com.newrelic.api.agent.DatastoreParameters;
import com.newrelic.api.agent.TracedMethod;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.dax.Configuration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class DAXUtilTest {

    private CloudApi previousCloudApi;
    private Configuration configuration;

    @Before
    public void setup() {
        previousCloudApi = AgentBridge.cloud;
        AgentBridge.cloud = mock(CloudApi.class);
    }

    @After
    public void tearDown() {
        AgentBridge.cloud = previousCloudApi;
    }

    @Test
    public void testFindRegion() {
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        assertEquals(Region.US_EAST_2, DAXUtil.findRegion(configuration));
    }

    @Test
    public void testFindRegion_usEast1() {
        // Test that findRegion correctly returns US_EAST_1
        configuration = createConfigurationWithRegion(Region.US_EAST_1);
        assertEquals(Region.US_EAST_1, DAXUtil.findRegion(configuration));
    }

    @Test
    public void testGetPartitionFromRegion() {
        assertEquals("aws", DAXUtil.getPartitionFromRegion(Region.US_EAST_1));
        assertEquals("aws-us-gov", DAXUtil.getPartitionFromRegion(Region.US_GOV_EAST_1));
        assertEquals("aws-cn", DAXUtil.getPartitionFromRegion(Region.CN_NORTH_1));
        assertEquals("aws-iso", DAXUtil.getPartitionFromRegion(Region.of("us-iso-east-1")));
        assertEquals("aws", DAXUtil.getPartitionFromRegion(Region.of("mars-north-1")));
        assertNull(DAXUtil.getPartitionFromRegion(null));
    }

    @Test
    public void testGetArnAlternatePartitions() {
        Object sdkClient = new Object();
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");

        assertEquals("arn:aws-us-gov:dynamodb:us-gov-west-1:123456789:table/test",
                DAXUtil.getArn("test", sdkClient, createConfigurationWithRegion(Region.US_GOV_WEST_1)));
        assertEquals("arn:aws-cn:dynamodb:cn-north-1:123456789:table/test",
                DAXUtil.getArn("test", sdkClient, createConfigurationWithRegion(Region.CN_NORTH_1)));
        assertEquals("arn:aws-iso:dynamodb:us-iso-east-1:123456789:table/test",
                DAXUtil.getArn("test", sdkClient, createConfigurationWithRegion(Region.of("us-iso-east-1"))));
    }

    @Test
    public void testGetArnUnknownRegionUsesDefault() {
        Object sdkClient = new Object();
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");

        assertEquals("arn:aws:dynamodb:foo-north-1:123456789:table/test",
                DAXUtil.getArn("test", sdkClient, createConfigurationWithRegion(Region.of("foo-north-1"))));
    }


    @Test
    public void testGetArn() {
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        Object sdkClient = new Object();
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        String table = "test";

        String arn = DAXUtil.getArn(table, sdkClient, configuration);
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/test", arn);
    }

    @Test
    public void testGetArn_withAccessKey() {
        Object sdkClient = new Object();
        String table = "test";
        configuration = createConfigurationWithRegion(Region.US_EAST_2);

        when(AgentBridge.cloud.decodeAwsAccountId(anyString())).thenReturn("123456789");

        String arn = DAXUtil.getArn(table, sdkClient, configuration);
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/test", arn);
    }

    @Test
    public void testGetArn_withoutAccountId() {
        Object sdkClient = new Object();
        String table = "test";
        configuration = createConfigurationWithRegion(Region.US_EAST_2);

        String arn = DAXUtil.getArn(table, sdkClient, configuration);
        assertNull(arn);
    }

    @Test
    public void testGetArn_withoutTable() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");

        String arn = DAXUtil.getArn(null, sdkClient, configuration);
        assertNull(arn);
    }

    @Test
    public void testGetArn_withUsEast1Region() {
        // Test ARN generation with US_EAST_1 region
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_1);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        String table = "test";

        String arn = DAXUtil.getArn(table, sdkClient, configuration);
        assertEquals("arn:aws:dynamodb:us-east-1:123456789:table/test", arn);
    }

    @Test
    public void testRecordExternal() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        String table = "test";
        TracedMethod tracedMethod = mock(TracedMethod.class);
        String operation = "getItem";

        DAXUtil.recordExternal(tracedMethod, operation, table, sdkClient, configuration);

        ArgumentCaptor<DatastoreParameters> externalParamsCaptor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(externalParamsCaptor.capture());
        DatastoreParameters params = externalParamsCaptor.getValue();
        assertEquals("DAX", params.getProduct());
        assertEquals("test", params.getCollection());
        assertEquals("getItem", params.getOperation());
        assertEquals("my-cluster.l6fzcv.dax-clusters.us-east-2.amazonaws.com", params.getHost());
        assertEquals(Integer.valueOf(8111), params.getPort());
        assertNull(params.getPathOrId());
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/test", params.getCloudResourceId());
        assertNull(params.getDatabaseName());
    }

    @Test
    public void testRecordExternal_withoutClientConfig() {
        Object sdkClient = new Object();
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        String table = "test";
        TracedMethod tracedMethod = mock(TracedMethod.class);
        String operation = "getItem";

        DAXUtil.recordExternal(tracedMethod, operation, table, sdkClient, null);

        ArgumentCaptor<DatastoreParameters> externalParamsCaptor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(externalParamsCaptor.capture());
        DatastoreParameters params = externalParamsCaptor.getValue();
        assertEquals("DAX", params.getProduct());
        assertEquals("test", params.getCollection());
        assertEquals("getItem", params.getOperation());
        assertEquals("amazon", params.getHost());
        assertNull(params.getPort());
        assertNull(params.getPathOrId());
        assertNull(params.getCloudResourceId());
        assertNull(params.getDatabaseName());
    }

    @Test
    public void testRecordExternal_emptyHost() {
        Object sdkClient = new Object();
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        // Configuration with empty URL results in empty host
        Configuration config = createConfigurationWithEmptyHost();
        TracedMethod tracedMethod = mock(TracedMethod.class);

        DAXUtil.recordExternal(tracedMethod, "getItem", "test", sdkClient, config);

        ArgumentCaptor<DatastoreParameters> captor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(captor.capture());
        // Should fall back to default host when host is empty
        assertEquals("amazon", captor.getValue().getHost());
    }

    @Test
    public void testRecordExternal_nullAccessKey() {
        Object sdkClient = new Object();
        // No cloud account info and credentials with null accessKeyId
        Configuration config = createConfigurationWithNullAccessKey();
        TracedMethod tracedMethod = mock(TracedMethod.class);

        DAXUtil.recordExternal(tracedMethod, "getItem", "test", sdkClient, config);

        ArgumentCaptor<DatastoreParameters> captor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(captor.capture());
        // ARN should be null when account ID cannot be determined
        assertNull(captor.getValue().getCloudResourceId());
    }

    @Test(expected = software.amazon.awssdk.core.exception.SdkClientException.class)
    public void testConfigurationBuild_credentialsResolveReturnsNull_throwsException() {
        // When credentials cannot be resolved, the AWS SDK throws during Configuration.build()
        AwsCredentialsProvider credentialsProvider = mock(AwsCredentialsProvider.class);
        when(credentialsProvider.resolveCredentials()).thenReturn(null);

        Configuration.builder()
                .region(Region.US_EAST_2)
                .credentialsProvider(credentialsProvider)
                .url("dax://my-cluster.l6fzcv.dax-clusters.us-east-2.amazonaws.com")
                .build();
    }

    @Test
    public void testGetArn_batchOperation() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");

        String arn = DAXUtil.getArn("batch", sdkClient, configuration);
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/batch", arn);
    }

    @Test
    public void testGetArn_transactionOperation() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");

        String arn = DAXUtil.getArn("transaction", sdkClient, configuration);
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/transaction", arn);
    }

    @Test
    public void testRecordExternal_batchGetItem() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        TracedMethod tracedMethod = mock(TracedMethod.class);

        DAXUtil.recordExternal(tracedMethod, "batchGetItem", "batch", sdkClient, configuration);

        ArgumentCaptor<DatastoreParameters> captor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(captor.capture());
        DatastoreParameters params = captor.getValue();
        assertEquals("batchGetItem", params.getOperation());
        assertEquals("batch", params.getCollection());
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/batch", params.getCloudResourceId());
    }

    @Test
    public void testRecordExternal_transactWriteItems() {
        Object sdkClient = new Object();
        configuration = createConfigurationWithRegion(Region.US_EAST_2);
        when(AgentBridge.cloud.getAccountInfo(eq(sdkClient), eq(CloudAccountInfo.AWS_ACCOUNT_ID)))
                .thenReturn("123456789");
        TracedMethod tracedMethod = mock(TracedMethod.class);

        DAXUtil.recordExternal(tracedMethod, "transactWriteItems", "transaction", sdkClient, configuration);

        ArgumentCaptor<DatastoreParameters> captor = ArgumentCaptor.forClass(DatastoreParameters.class);
        verify(tracedMethod).reportAsExternal(captor.capture());
        DatastoreParameters params = captor.getValue();
        assertEquals("transactWriteItems", params.getOperation());
        assertEquals("transaction", params.getCollection());
        assertEquals("arn:aws:dynamodb:us-east-2:123456789:table/transaction", params.getCloudResourceId());
    }

    private Configuration createConfigurationWithRegion(Region region) {
        AwsCredentialsProvider credentialsProvider;
        credentialsProvider = mock(AwsCredentialsProvider.class, RETURNS_DEEP_STUBS);
        when(credentialsProvider.resolveCredentials().accessKeyId()).thenReturn("accessKey");

        return Configuration.builder()
                .region(region)
                .credentialsProvider(credentialsProvider)
                .url("dax://my-cluster.l6fzcv.dax-clusters.us-east-2.amazonaws.com")
                .build();
    }

    private Configuration createConfigurationWithEmptyHost() {
        AwsCredentialsProvider credentialsProvider = mock(AwsCredentialsProvider.class, RETURNS_DEEP_STUBS);
        when(credentialsProvider.resolveCredentials().accessKeyId()).thenReturn("accessKey");

        // Using endpoints() with empty list or minimal config to get empty host
        return Configuration.builder()
                .region(Region.US_EAST_2)
                .credentialsProvider(credentialsProvider)
                .build();
    }

    private Configuration createConfigurationWithNullAccessKey() {
        // Create a Configuration with credentials that have null accessKeyId.
        // This tests the code path where account ID cannot be determined from credentials.
        AwsCredentialsProvider credentialsProvider = mock(AwsCredentialsProvider.class, RETURNS_DEEP_STUBS);
        when(credentialsProvider.resolveCredentials().accessKeyId()).thenReturn(null);
        // secretAccessKey is required for SDK validation
        when(credentialsProvider.resolveCredentials().secretAccessKey()).thenReturn("secretKey");

        return Configuration.builder()
                .region(Region.US_EAST_2)
                .credentialsProvider(credentialsProvider)
                .url("dax://my-cluster.l6fzcv.dax-clusters.us-east-2.amazonaws.com")
                .build();
    }
}
