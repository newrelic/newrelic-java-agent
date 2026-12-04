package com.newrelic.agent.bridge.aws;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AwsPartitionUtilTest {

    @Test
    public void testResolvePartitionCommercialRegions() {
        assertEquals("aws", AwsPartitionUtil.resolvePartition("us-east-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("eu-west-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("ap-southeast-2"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("sa-east-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("ca-central-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("me-south-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("af-south-1"));
    }

    @Test
    public void testResolvePartitionGovRegions() {
        assertEquals("aws-us-gov", AwsPartitionUtil.resolvePartition("us-gov-east-1"));
        assertEquals("aws-us-gov", AwsPartitionUtil.resolvePartition("us-gov-west-1"));
    }

    @Test
    public void testResolvePartitionChinaRegions() {
        assertEquals("aws-cn", AwsPartitionUtil.resolvePartition("cn-north-1"));
        assertEquals("aws-cn", AwsPartitionUtil.resolvePartition("cn-northwest-1"));
    }

    @Test
    public void testResolvePartitionIsoRegions() {
        assertEquals("aws-iso", AwsPartitionUtil.resolvePartition("us-iso-east-1"));
        assertEquals("aws-iso", AwsPartitionUtil.resolvePartition("us-iso-west-1"));
    }

    @Test
    public void testResolvePartitionIsoBRegions() {
        assertEquals("aws-iso-b", AwsPartitionUtil.resolvePartition("us-isob-east-1"));
    }

    @Test
    public void testResolvePartitionIsoERegions() {
        assertEquals("aws-iso-e", AwsPartitionUtil.resolvePartition("eu-isoe-west-1"));
    }

    @Test
    public void resolvePartitionIsoFRegions() {
        assertEquals("aws-iso-f", AwsPartitionUtil.resolvePartition("us-isof-south-1"));
        assertEquals("aws-iso-f", AwsPartitionUtil.resolvePartition("us-isof-east-1"));
    }

    @Test
    public void resolvePartitionEuscRegions() {
        assertEquals("aws-eusc", AwsPartitionUtil.resolvePartition("eusc-de-east-1"));
    }

    //Keys added to the lookup table should always include their closing character (a hyphen), otherwise
    //they may overlap and return the wrong partition. This test checks that similar regions
    //all starting with "us-iso" are still mapped to the correct (different) partitions.
    @Test
    public void resolvePartitionHandlesOverlappingIsoPrefixes() {
        assertEquals("aws-iso", AwsPartitionUtil.resolvePartition("us-iso-east-1"));
        assertEquals("aws-iso-b", AwsPartitionUtil.resolvePartition("us-isob-east-1"));
        assertEquals("aws-iso-f", AwsPartitionUtil.resolvePartition("us-isof-east-1"));
    }

    @Test
    public void testResolvePartitionNullRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.resolvePartition(null));
    }

    @Test
    public void testResolvePartitionEmptyRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.resolvePartition(""));
    }

    @Test
    public void testResolvePartitionInvalidRegionReturnsDefault() {
        assertEquals("aws", AwsPartitionUtil.resolvePartition("mars-north-1"));
        assertEquals("aws", AwsPartitionUtil.resolvePartition("local"));
    }
    
}
