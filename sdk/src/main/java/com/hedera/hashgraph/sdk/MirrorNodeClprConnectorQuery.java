// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import org.jspecify.annotations.Nullable;

/** Looks up an active CLPR Connector on a specific Channel. The lookup requires no operator. */
public final class MirrorNodeClprConnectorQuery {
    private @Nullable ByteString channelId;
    private @Nullable ByteString connectorId;

    /**
     * Sets the ID of the parent Channel.
     *
     * @param channelId the 32-byte Channel ID
     * @return {@code this}
     */
    public MirrorNodeClprConnectorQuery setChannelId(byte[] channelId) {
        this.channelId = ByteString.copyFrom(ClprOwnership.requireBytes32(channelId, "channelId"));
        return this;
    }

    /**
     * Sets the ID of the Connector to look up.
     *
     * @param connectorId the 32-byte Connector ID
     * @return {@code this}
     */
    public MirrorNodeClprConnectorQuery setConnectorId(byte[] connectorId) {
        this.connectorId = ByteString.copyFrom(ClprOwnership.requireBytes32(connectorId, "connectorId"));
        return this;
    }

    /**
     * Fetches one exact active Connector through the client's configured Mirror Node REST endpoint.
     *
     * @param client the SDK client
     * @return the Connector record
     * @throws PrecheckStatusException with CLPR_CONNECTOR_NOT_FOUND if deleted, absent, or not yet ingested
     */
    public MirrorNodeClprConnector execute(Client client) throws PrecheckStatusException {
        var expectedChannel = MirrorNodeClprLookup.requiredId(channelId, "channelId");
        var expectedConnector = MirrorNodeClprLookup.requiredId(connectorId, "connectorId");
        var channel = MirrorNodeClprLookup.hexId(expectedChannel);
        var connector = MirrorNodeClprLookup.hexId(expectedConnector);
        var path = "/clpr/channels/" + channel + "/connectors?connector.id=";
        var row = MirrorNodeClprLookup.fetch(
                client,
                path + "eq:" + connector + "&status=eq:ACTIVE",
                path + connector,
                "connectors",
                Status.CLPR_CONNECTOR_NOT_FOUND);
        if (!expectedChannel.equals(MirrorNodeClprLookup.bytes(row, "channel_id"))
                || !expectedConnector.equals(MirrorNodeClprLookup.bytes(row, "connector_id"))) {
            throw new IllegalStateException("Mirror Node CLPR response has a mismatched Channel or Connector ID");
        }
        var deleted = row.get("deleted");
        var hasDeletionFlag = deleted != null && !deleted.isJsonNull();
        if (hasDeletionFlag
                && (!deleted.isJsonPrimitive() || !deleted.getAsJsonPrimitive().isBoolean())) {
            throw new IllegalStateException("Invalid Mirror Node CLPR Connector deletion flag");
        }
        if (hasDeletionFlag && deleted.getAsBoolean()) {
            throw new PrecheckStatusException(Status.CLPR_CONNECTOR_NOT_FOUND, null);
        }
        var status = MirrorNodeClprLookup.text(row, "status");
        if (!"ACTIVE".equals(status) && !(status == null && hasDeletionFlag)) {
            throw new IllegalStateException("Mirror Node CLPR response does not identify an active Connector");
        }
        var stake = MirrorNodeClprLookup.uint64(row, "locked_stake");
        if (stake < 0) {
            throw new IllegalStateException("Mirror Node CLPR locked stake exceeds the signed tinybar range");
        }
        return new MirrorNodeClprConnector(
                expectedChannel,
                expectedConnector,
                MirrorNodeClprLookup.contract(row, "connector_contract_id"),
                MirrorNodeClprLookup.adminKey(row.getAsJsonObject("admin_key")),
                Hbar.fromTinybars(stake),
                MirrorNodeClprLookup.uint64(row, "in_flight_message_count"),
                MirrorNodeClprLookup.uint64(row, "slash_count"),
                MirrorNodeClprLookup.timestamp(row, "created_timestamp"));
    }
}
