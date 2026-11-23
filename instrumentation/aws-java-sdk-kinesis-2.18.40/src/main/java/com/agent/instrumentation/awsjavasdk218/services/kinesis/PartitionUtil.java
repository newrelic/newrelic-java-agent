package com.agent.instrumentation.awsjavasdk218.services.kinesis;

import software.amazon.awssdk.regions.Region;

import java.util.HashMap;
import java.util.Map;

/**
 * Utility class to extract information about a partition from a Region.
 */
public class PartitionUtil {
    static final String DEFAULT_PARTITION = "aws";
    static final Map<String, String> regionPrefixToPartitionMapper = new HashMap<>();

    static {
        regionPrefixToPartitionMapper.put("us-gov-", "aws-us-gov");
        regionPrefixToPartitionMapper.put("us-isof-", "aws-iso-f");
        regionPrefixToPartitionMapper.put("us-isoe-", "aws-iso-e");
        regionPrefixToPartitionMapper.put("us-isob-", "aws-iso-b");
        regionPrefixToPartitionMapper.put("us-iso-", "aws-iso");
        regionPrefixToPartitionMapper.put("us-eusc-", "aws-eusc");
        regionPrefixToPartitionMapper.put("cn-", "aws-cn");
    }

    public static String getPartitionFromRegion(Region region) {
        return region.metadata().partition().name();
    }

    public static String getPartitionFromRegionName(String regionName) {
        //Run a series of checks on the region name to derive the correct partition.
        for (Map.Entry<String, String> entry : regionPrefixToPartitionMapper.entrySet()) {
            if (regionName.startsWith(entry.getKey())) {
                return entry.getValue();
            }
        }
        return DEFAULT_PARTITION;
    }
}
