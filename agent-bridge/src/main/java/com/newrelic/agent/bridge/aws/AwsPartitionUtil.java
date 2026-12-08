/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.bridge.aws;

import java.util.HashMap;
import java.util.Map;

/**
 * Maintains a lookup table of all known AWS partitions based on the region prefix.
 * <p>
 * This is shared across various AWS SDK modules for the construction of partition-aware ARNs
 * and is subject to change at any time. The lookup relies on having non-overlapping region prefixes.
 * If you add an entry to the table, be sure to include the complete prefix ("us-iso-") and not a
 * partial prefix ("us-iso"), otherwise prefixes may overlap and the simple .startsWith check may fail.
 * </p>
 * <p>
 *  Callers of this lookup table SHOULD prefer SDK-supported ways of retrieving the partition before
 *  resorting to the lookup.
 * </p>
 */
public class AwsPartitionUtil {
    private static final String DEFAULT_PARTITION = "aws";
    private static final Map<String, String> regionPrefixToPartitionMapper = new HashMap<>();

    static {
        regionPrefixToPartitionMapper.put("us-gov-", "aws-us-gov");
        regionPrefixToPartitionMapper.put("us-isof-", "aws-iso-f");
        regionPrefixToPartitionMapper.put("eu-isoe-", "aws-iso-e");
        regionPrefixToPartitionMapper.put("us-isob-", "aws-iso-b");
        regionPrefixToPartitionMapper.put("us-iso-", "aws-iso");
        regionPrefixToPartitionMapper.put("eusc-", "aws-eusc");
        regionPrefixToPartitionMapper.put("cn-", "aws-cn");
    }


    public static String lookupPartition(String region) {
        if (region != null) {
            for (Map.Entry<String, String> entry : regionPrefixToPartitionMapper.entrySet()) {
                if (region.startsWith(entry.getKey())) {
                    return entry.getValue();
                }
            }
        }
        return DEFAULT_PARTITION;
    }
}
