// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * An active CLPR Connector from Mirror Node.
 * Counter components hold the raw 64 bits of unsigned integers.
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
public record MirrorNodeClprConnector(
        ByteString channelId,
        ByteString connectorId,
        @Nullable ContractId connectorContractId,
        Key adminKey,
        Hbar lockedStake,
        long inFlightMessageCount,
        long slashCount,
        Instant createdTimestamp) {}
