// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import org.jspecify.annotations.Nullable;

/** Looks up a completed CLPR Channel by ID. The lookup requires no operator. */
public final class MirrorNodeClprChannelQuery {
    private @Nullable ByteString channelId;

    /**
     * Sets the ID of the Channel to look up.
     *
     * @param channelId the 32-byte Channel ID
     * @return {@code this}
     */
    public MirrorNodeClprChannelQuery setChannelId(byte[] channelId) {
        this.channelId = ByteString.copyFrom(ClprOwnership.requireBytes32(channelId, "channelId"));
        return this;
    }

    /**
     * Fetches one exact Channel through the client's configured Mirror Node REST endpoint.
     *
     * @param client the SDK client
     * @return the Channel record
     * @throws PrecheckStatusException with CLPR_CHANNEL_NOT_FOUND if the row is absent or not yet ingested
     */
    public MirrorNodeClprChannel execute(Client client) throws PrecheckStatusException {
        var expectedId = MirrorNodeClprLookup.requiredId(channelId, "channelId");
        var id = MirrorNodeClprLookup.hexId(expectedId);
        var path = "/clpr/channels?channel.id=";
        var row = MirrorNodeClprLookup.fetch(
                client, path + "eq:" + id, path + id, "channels", Status.CLPR_CHANNEL_NOT_FOUND);
        if (!expectedId.equals(MirrorNodeClprLookup.bytes(row, "channel_id"))) {
            throw new IllegalStateException("Mirror Node CLPR response has a mismatched Channel ID");
        }
        return new MirrorNodeClprChannel(
                expectedId,
                MirrorNodeClprLookup.required(row, "chain_id"),
                MirrorNodeClprChannel.ChannelStatus.valueOf(MirrorNodeClprLookup.required(row, "status")),
                MirrorNodeClprLookup.contract(row, "verifier_contract_id"),
                MirrorNodeClprLookup.bytes(row, "verifier_fingerprint"),
                MirrorNodeClprLookup.bytes(row, "trust_anchor_id"),
                MirrorNodeClprLookup.uint64(row, "next_message_id"),
                MirrorNodeClprLookup.uint64(row, "acked_message_id"),
                MirrorNodeClprLookup.uint64(row, "received_message_id"),
                MirrorNodeClprLookup.timestamp(row, "created_timestamp"),
                MirrorNodeClprLookup.timestamp(row.getAsJsonObject("timestamp"), "from"));
    }
}
