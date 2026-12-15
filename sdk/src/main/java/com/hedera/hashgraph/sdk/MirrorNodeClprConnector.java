// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * An active CLPR Connector from Mirror Node.
 * Counter components hold the raw 64 bits of unsigned integers.
 */
public final class MirrorNodeClprConnector {
    private final ByteString channelId;
    private final ByteString connectorId;
    private final @Nullable ContractId connectorContractId;
    private final com.hedera.hashgraph.sdk.proto.Key adminKey;
    private final Hbar lockedStake;
    private final long inFlightMessageCount;
    private final long slashCount;
    private final Instant createdTimestamp;

    /**
     * Creates an active Connector result.
     *
     * @param channelId the parent Channel ID
     * @param connectorId the Connector ID
     * @param connectorContractId the Connector contract, if reported
     * @param adminKey the administrative key
     * @param lockedStake the payer-funded stake
     * @param inFlightMessageCount the count of messages awaiting acknowledgment
     * @param slashCount the number of times the Connector has been slashed
     * @param createdTimestamp when the Connector was created
     */
    public MirrorNodeClprConnector(
            ByteString channelId,
            ByteString connectorId,
            @Nullable ContractId connectorContractId,
            Key adminKey,
            Hbar lockedStake,
            long inFlightMessageCount,
            long slashCount,
            Instant createdTimestamp) {
        this.channelId = channelId;
        this.connectorId = connectorId;
        this.connectorContractId = connectorContractId;
        this.adminKey = adminKey.toProtobufKey();
        this.lockedStake = lockedStake;
        this.inFlightMessageCount = inFlightMessageCount;
        this.slashCount = slashCount;
        this.createdTimestamp = createdTimestamp;
    }

    /** @return the parent Channel ID */
    public ByteString channelId() {
        return channelId;
    }

    /** @return the Connector ID */
    public ByteString connectorId() {
        return connectorId;
    }

    /** @return the Connector contract, if reported */
    public @Nullable ContractId connectorContractId() {
        return connectorContractId;
    }

    /** @return the administrative key */
    public Key adminKey() {
        return Objects.requireNonNull(Key.fromProtobufKey(adminKey));
    }

    /** @return the complete protobuf key, including its type and any nested keys */
    public byte[] adminKeyBytes() {
        return adminKey.toByteArray();
    }

    /** @return the payer-funded stake */
    public Hbar lockedStake() {
        return lockedStake;
    }

    /** @return the count of messages awaiting acknowledgment */
    public long inFlightMessageCount() {
        return inFlightMessageCount;
    }

    /** @return the number of times the Connector has been slashed */
    public long slashCount() {
        return slashCount;
    }

    /** @return when the Connector was created */
    public Instant createdTimestamp() {
        return createdTimestamp;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MirrorNodeClprConnector that)) {
            return false;
        }
        return Objects.equals(channelId, that.channelId)
                && Objects.equals(connectorId, that.connectorId)
                && Objects.equals(connectorContractId, that.connectorContractId)
                && Objects.equals(adminKey, that.adminKey)
                && Objects.equals(lockedStake, that.lockedStake)
                && inFlightMessageCount == that.inFlightMessageCount
                && slashCount == that.slashCount
                && Objects.equals(createdTimestamp, that.createdTimestamp);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                channelId,
                connectorId,
                connectorContractId,
                adminKey,
                lockedStake,
                inFlightMessageCount,
                slashCount,
                createdTimestamp);
    }

    @Override
    public String toString() {
        return "MirrorNodeClprConnector[channelId=" + channelId
                + ", connectorId=" + connectorId
                + ", connectorContractId=" + connectorContractId
                + ", adminKey=" + adminKey()
                + ", lockedStake=" + lockedStake
                + ", inFlightMessageCount=" + inFlightMessageCount
                + ", slashCount=" + slashCount
                + ", createdTimestamp=" + createdTimestamp
                + ']';
    }
}
