/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.bridge.aws;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AwsPartitionUtilTest {

    @Test
    public void testResolvePartitionCommercialRegions() {
        assertEquals("aws", AwsPartitionUtil.lookupPartition("us-east-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("eu-west-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("ap-southeast-2"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("sa-east-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("ca-central-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("me-south-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("af-south-1"));
    }

    @Test
    public void testResolvePartitionGovRegions() {
        assertEquals("aws-us-gov", AwsPartitionUtil.lookupPartition("us-gov-east-1"));
        assertEquals("aws-us-gov", AwsPartitionUtil.lookupPartition("us-gov-west-1"));
    }

    @Test
    public void testResolvePartitionChinaRegions() {
        assertEquals("aws-cn", AwsPartitionUtil.lookupPartition("cn-north-1"));
        assertEquals("aws-cn", AwsPartitionUtil.lookupPartition("cn-northwest-1"));
    }

    @Test
    public void testResolvePartitionIsoRegions() {
        assertEquals("aws-iso", AwsPartitionUtil.lookupPartition("us-iso-east-1"));
        assertEquals("aws-iso", AwsPartitionUtil.lookupPartition("us-iso-west-1"));
    }

    @Test
    public void testResolvePartitionIsoBRegions() {
        assertEquals("aws-iso-b", AwsPartitionUtil.lookupPartition("us-isob-east-1"));
    }

    @Test
    public void testResolvePartitionIsoERegions() {
        assertEquals("aws-iso-e", AwsPartitionUtil.lookupPartition("eu-isoe-west-1"));
    }

    @Test
    public void resolvePartitionIsoFRegions() {
        assertEquals("aws-iso-f", AwsPartitionUtil.lookupPartition("us-isof-south-1"));
        assertEquals("aws-iso-f", AwsPartitionUtil.lookupPartition("us-isof-east-1"));
    }

    @Test
    public void resolvePartitionEuscRegions() {
        assertEquals("aws-eusc", AwsPartitionUtil.lookupPartition("eusc-de-east-1"));
    }

    //Keys added to the lookup table should always include their closing character (a hyphen), otherwise
    //they may overlap and return the wrong partition. This test checks that similar regions
    //all starting with "us-iso" are still mapped to the correct (different) partitions.
    @Test
    public void resolvePartitionHandlesOverlappingIsoPrefixes() {
        assertEquals("aws-iso", AwsPartitionUtil.lookupPartition("us-iso-east-1"));
        assertEquals("aws-iso-b", AwsPartitionUtil.lookupPartition("us-isob-east-1"));
        assertEquals("aws-iso-f", AwsPartitionUtil.lookupPartition("us-isof-east-1"));
    }

    @Test
    public void testResolvePartitionNullRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.lookupPartition(null));
    }

    @Test
    public void testResolvePartitionEmptyRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.lookupPartition(""));
    }

    @Test
    public void testResolvePartitionInvalidRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.lookupPartition("foo-north-1"));
        assertEquals("aws", AwsPartitionUtil.lookupPartition("local"));
    }

}
