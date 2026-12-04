package com.agent.instrumentation.awsjavasdk218.services.kinesis;

import com.newrelic.agent.bridge.AgentBridge;
import com.newrelic.agent.bridge.aws.AwsPartitionUtil;
import com.newrelic.api.agent.CloudAccountInfo;
import software.amazon.awssdk.awscore.client.config.AwsClientOption;
import software.amazon.awssdk.core.client.config.SdkClientConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.RegionMetadata;

import java.util.Objects;

public class StreamRawData {
    private final String streamName;
    private final String providedArn;
    private final String accountId;
    private final String region;
    private final String partition;

    public StreamRawData(String streamName, String providedArn, Object client, SdkClientConfiguration config) {
        this.streamName = streamName;
        this.providedArn = providedArn;
        this.accountId = AgentBridge.cloud.getAccountInfo(client, CloudAccountInfo.AWS_ACCOUNT_ID);

        //use the Region api to retrieve both the region and the partition if a config was provided.
        Region sdkRegion = getRegionFromConfig(config);
        this.region = sdkRegion == null ? null : sdkRegion.toString();
        this.partition = getPartitionFromRegion(sdkRegion);
    }

    public String getStreamName() {
        return streamName;
    }

    public String getProvidedArn() {
        return providedArn;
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
                Objects.equals(providedArn, that.providedArn) &&
                Objects.equals(region, that.region) &&
                Objects.equals(accountId, that.accountId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(streamName, providedArn, region, accountId);
    }

    private static Region getRegionFromConfig(SdkClientConfiguration config) {
        if (config == null) {
            return null;
        }
        return config.option(AwsClientOption.AWS_REGION);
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
