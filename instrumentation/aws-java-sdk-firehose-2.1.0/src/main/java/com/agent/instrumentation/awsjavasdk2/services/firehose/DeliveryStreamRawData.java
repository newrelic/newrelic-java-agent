package com.agent.instrumentation.awsjavasdk2.services.firehose;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.aws.AwsPartitionUtil;
import com.newrelic.api.agent.CloudAccountInfo;
import software.amazon.awssdk.awscore.client.config.AwsClientOption;
import software.amazon.awssdk.core.client.config.SdkClientConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.RegionMetadata;

import java.util.Objects;

public class DeliveryStreamRawData {
    private final String streamName;
    private final String accountId;
    private final String region;
    private final String partition;

    public DeliveryStreamRawData(String streamName, Object client, SdkClientConfiguration config) {
        this.streamName = streamName;
        this.accountId = AgentBridge.cloud.getAccountInfo(client, CloudAccountInfo.AWS_ACCOUNT_ID);
        Region sdkRegion = getRegionFromConfig(config);
        this.region = sdkRegion == null ? null : sdkRegion.toString();
        this.partition = getPartitionFromRegion(sdkRegion);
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
        if (!(o instanceof DeliveryStreamRawData)) {
            return false;
        }
        DeliveryStreamRawData that = (DeliveryStreamRawData) o;
        return Objects.equals(streamName, that.streamName) &&
                Objects.equals(region, that.region) &&
                Objects.equals(accountId, that.accountId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(streamName, region, accountId);
    }

    private static Region getRegionFromConfig(SdkClientConfiguration config) {
        if (config == null) {
            return null;
        }
        Region option = config.option(AwsClientOption.AWS_REGION);
        if (option == null) {
            return null;
        }
        return option;
    }

    //For v2 modules like this one, the partition is available via the metadata api.
    //If the sdk doesn't recognize the region, it will fall back to the Agent Bridge's lookup table.
    protected static String getPartitionFromRegion(Region region) {
        if (region == null) {
            return null;
        }
        RegionMetadata metadata = region.metadata();
        if (metadata != null && metadata.partition() != null) {
            return metadata.partition().id();
        }
        return AwsPartitionUtil.resolvePartition(region.toString());
    }

}
