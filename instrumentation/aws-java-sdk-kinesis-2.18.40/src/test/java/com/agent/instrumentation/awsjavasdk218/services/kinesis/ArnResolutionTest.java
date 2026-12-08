/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.agent.instrumentation.awsjavasdk218.services.kinesis;

import org.junit.Test;
import software.amazon.awssdk.awscore.client.config.AwsClientOption;
import software.amazon.awssdk.core.client.config.SdkClientConfiguration;
import software.amazon.awssdk.regions.Region;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Tests the resolution of ARNs in KinesisUtil, primarily for the case the provided ARN is partial (missing its region).
 */
public class ArnResolutionTest {

    @Test
    public void completeArnIsNotModified() {
        //aws commercial
        String completeArn = "arn:aws:kinesis:us-west-2:111111111111:stream/stream-name";
        StreamRawData data = rawData(completeArn, Region.US_EAST_1);
        assertEquals(completeArn, KinesisUtil.createArn(data));

        //aws gov
        completeArn = "arn:aws-us-gov:kinesis:us-gov-west-1:111111111111:stream/stream-name";
        data = rawData(completeArn, Region.US_EAST_1);
        assertEquals(completeArn, KinesisUtil.createArn(data));
    }

    @Test
    public void partialArnGetsRegionFromClient() {
        //aws commercial
        StreamRawData data = rawData("arn:aws:kinesis::111111111111:stream/stream-name", Region.US_EAST_1);
        assertEquals("arn:aws:kinesis:us-east-1:111111111111:stream/stream-name", KinesisUtil.createArn(data));

        //aws gov
        data = rawData("arn:aws-us-gov:kinesis::111111111111:stream/stream-name", Region.US_GOV_EAST_1);
        assertEquals("arn:aws-us-gov:kinesis:us-gov-east-1:111111111111:stream/stream-name", KinesisUtil.createArn(data));

        //aws china
        data = rawData("arn:aws-cn:kinesis::111111111111:stream/stream-name", Region.CN_NORTH_1);
        assertEquals("arn:aws-cn:kinesis:cn-north-1:111111111111:stream/stream-name", KinesisUtil.createArn(data));
    }

    @Test
    public void partialConsumerArnIsReducedToStreamArn() {
        //aws commercial
        StreamRawData data = rawData("arn:aws:kinesis::111111111111:stream/stream-name/consumer/my-consumer:1", Region.US_WEST_2);
        assertEquals("arn:aws:kinesis:us-west-2:111111111111:stream/stream-name", KinesisUtil.createArn(data));

        //gov
        data = rawData("arn:aws-us-gov:kinesis::111111111111:stream/stream-name/consumer/my-consumer:1", Region.US_GOV_WEST_1);
        assertEquals("arn:aws-us-gov:kinesis:us-gov-west-1:111111111111:stream/stream-name", KinesisUtil.createArn(data));
    }

    //This is a weird edge case that I don't think is possible, but in case it is... we'll record the partition as whatever
    //is in the provided partial arn, not whatever would match the region.
    @Test
    public void partialArnKeepsItsOwnPartitionWhenClientIsInDifferentPartition() {
        StreamRawData data = rawData("arn:aws-cn:kinesis::111111111111:stream/stream-name", Region.US_EAST_1);
        assertEquals("arn:aws-cn:kinesis:us-east-1:111111111111:stream/stream-name", KinesisUtil.createArn(data));
    }

    @Test
    public void partialArnWithNullOrEmptyConfigReturnsNull() {
        StreamRawData data = new StreamRawData(null, "arn:aws:kinesis::111111111111:stream/stream-name", new Object(), null);
        assertNull(KinesisUtil.createArn(data));

        SdkClientConfiguration emptyConfig = SdkClientConfiguration.builder().build();
        data = new StreamRawData(null, "arn:aws:kinesis::111111111111:stream/stream-name", new Object(), emptyConfig);
        assertNull(KinesisUtil.createArn(data));
    }


    private static StreamRawData rawData(String providedArn, Region region) {
        SdkClientConfiguration config = SdkClientConfiguration.builder().option(AwsClientOption.AWS_REGION, region).build();
        return new StreamRawData(null, providedArn, new Object(), config);
    }
}
