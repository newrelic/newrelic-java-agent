package com.agent.instrumentation.awsjavasdk1.services.kinesis;

import com.amazonaws.regions.Region;
import com.amazonaws.regions.RegionUtils;
import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.aws.AwsPartitionUtil;
import com.newrelic.api.agent.CloudAccountInfo;

import java.util.Objects;

public class StreamRawData {
    private final String streamName;
    private final String accountId;
    private final String region;
    private final String partition;

    public StreamRawData(String streamName, Object client, String region) {
        this.streamName = streamName;
        this.accountId = AgentBridge.cloud.getAccountInfo(client, CloudAccountInfo.AWS_ACCOUNT_ID);
        this.region = region;
        this.partition = getPartitionFromRegion(region);
    }

    public String getStreamName() {
        return streamName;
    }
    public String getAccountId() {
        return accountId;
    }

    public String getRegion() {
        return region;
    }

    public String getPartition() {
        return partition;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StreamRawData)) {
            return false;
        }
        StreamRawData that = (StreamRawData) o;
        return Objects.equals(streamName, that.streamName) &&
                Objects.equals(accountId, that.accountId) &&
                Objects.equals(region, that.region);
    }

    @Override
    public int hashCode() {
        return Objects.hash(streamName, accountId, region);
    }

    //The v1 sdk exposes the partition through its region metadata, but only for the regions it recognizes (it returns null
    //for the others). If the sdk doesn't recognize the region, it will fall back to the Agent Bridge's lookup table.
    private static String getPartitionFromRegion(String region) {
        if (region == null) {
            return null;
        }
        Region sdkRegion = RegionUtils.getRegion(region);
        if (sdkRegion != null) {
            String sdkPartition = sdkRegion.getPartition();
            if (sdkPartition != null) {
                return sdkPartition;
            }
        }
        return AwsPartitionUtil.resolvePartition(region);
    }
}