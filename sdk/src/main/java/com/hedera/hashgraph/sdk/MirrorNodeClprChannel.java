// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A completed CLPR Channel from Mirror Node.
 * Counter components hold the raw 64 bits of unsigned integers.
 */
public final class MirrorNodeClprChannel {
    private final ByteString channelId;
    private final String chainId;
    private final ChannelStatus status;
    private final @Nullable ContractId verifierContractId;
    private final @Nullable ByteString verifierFingerprint;
    private final @Nullable ByteString trustAnchorId;
    private final long nextMessageId;
    private final long ackedMessageId;
    private final long receivedMessageId;
    private final Instant createdTimestamp;
    private final Instant modifiedTimestamp;

    /**
     * Creates a completed Channel result.
     *
     * @param channelId the Channel ID
     * @param chainId the peer ledger chain ID
     * @param status the current Channel status
     * @param verifierContractId the local verifier contract
     * @param verifierFingerprint the verifier fingerprint, if reported
     * @param trustAnchorId the trust anchor ID, if reported
     * @param nextMessageId the next outgoing message ID
     * @param ackedMessageId the last acknowledged message ID
     * @param receivedMessageId the last received message ID
     * @param createdTimestamp when the Channel was created
     * @param modifiedTimestamp when the current state took effect
     */
    public MirrorNodeClprChannel(
            ByteString channelId,
            String chainId,
            ChannelStatus status,
            @Nullable ContractId verifierContractId,
            @Nullable ByteString verifierFingerprint,
            @Nullable ByteString trustAnchorId,
            long nextMessageId,
            long ackedMessageId,
            long receivedMessageId,
            Instant createdTimestamp,
            Instant modifiedTimestamp) {
        this.channelId = channelId;
        this.chainId = chainId;
        this.status = status;
        this.verifierContractId = verifierContractId;
        this.verifierFingerprint = verifierFingerprint;
        this.trustAnchorId = trustAnchorId;
        this.nextMessageId = nextMessageId;
        this.ackedMessageId = ackedMessageId;
        this.receivedMessageId = receivedMessageId;
        this.createdTimestamp = createdTimestamp;
        this.modifiedTimestamp = modifiedTimestamp;
    }

    /** @return the Channel ID */
    public ByteString channelId() {
        return channelId;
    }

    /** @return the peer ledger chain ID */
    public String chainId() {
        return chainId;
    }

    /** @return the current Channel status */
    public ChannelStatus status() {
        return status;
    }

    /** @return the local verifier contract */
    public @Nullable ContractId verifierContractId() {
        return verifierContractId;
    }

    /** @return the verifier fingerprint, if reported */
    public @Nullable ByteString verifierFingerprint() {
        return verifierFingerprint;
    }

    /** @return the trust anchor ID, if reported */
    public @Nullable ByteString trustAnchorId() {
        return trustAnchorId;
    }

    /** @return the next outgoing message ID */
    public long nextMessageId() {
        return nextMessageId;
    }

    /** @return the last acknowledged message ID */
    public long ackedMessageId() {
        return ackedMessageId;
    }

    /** @return the last received message ID */
    public long receivedMessageId() {
        return receivedMessageId;
    }

    /** @return when the Channel was created */
    public Instant createdTimestamp() {
        return createdTimestamp;
    }

    /** @return when the current state took effect */
    public Instant modifiedTimestamp() {
        return modifiedTimestamp;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MirrorNodeClprChannel that)) {
            return false;
        }
        return Objects.equals(channelId, that.channelId)
                && Objects.equals(chainId, that.chainId)
                && Objects.equals(status, that.status)
                && Objects.equals(verifierContractId, that.verifierContractId)
                && Objects.equals(verifierFingerprint, that.verifierFingerprint)
                && Objects.equals(trustAnchorId, that.trustAnchorId)
                && nextMessageId == that.nextMessageId
                && ackedMessageId == that.ackedMessageId
                && receivedMessageId == that.receivedMessageId
                && Objects.equals(createdTimestamp, that.createdTimestamp)
                && Objects.equals(modifiedTimestamp, that.modifiedTimestamp);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                channelId,
                chainId,
                status,
                verifierContractId,
                verifierFingerprint,
                trustAnchorId,
                nextMessageId,
                ackedMessageId,
                receivedMessageId,
                createdTimestamp,
                modifiedTimestamp);
    }

    @Override
    public String toString() {
        return "MirrorNodeClprChannel[channelId=" + channelId
                + ", chainId=" + chainId
                + ", status=" + status
                + ", verifierContractId=" + verifierContractId
                + ", verifierFingerprint=" + verifierFingerprint
                + ", trustAnchorId=" + trustAnchorId
                + ", nextMessageId=" + nextMessageId
                + ", ackedMessageId=" + ackedMessageId
                + ", receivedMessageId=" + receivedMessageId
                + ", createdTimestamp=" + createdTimestamp
                + ", modifiedTimestamp=" + modifiedTimestamp
                + ']';
    }

    /** Channel lifecycle status as reported by Mirror Node. */
    public enum ChannelStatus {
        ACTIVE,
        PAUSED,
        CLOSING,
        DRAINED,
        CLOSED,
        UNKNOWN
    }
}
