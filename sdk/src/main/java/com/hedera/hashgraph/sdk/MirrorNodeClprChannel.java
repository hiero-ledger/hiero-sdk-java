// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A completed CLPR Channel from Mirror Node.
 * Counter components hold the raw 64 bits of unsigned integers.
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
public record MirrorNodeClprChannel(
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
