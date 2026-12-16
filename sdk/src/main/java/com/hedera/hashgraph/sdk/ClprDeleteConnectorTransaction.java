// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.hedera.hashgraph.sdk.proto.ClprDeleteConnectorTransactionBody;
import com.hedera.hashgraph.sdk.proto.ClprServiceGrpc;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import com.hedera.hashgraph.sdk.proto.TransactionResponse;
import io.grpc.MethodDescriptor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Deletes a CLPR Connector and returns its locked stake only to the named account.
 * <p>
 * The Connector admin key and the explicitly named stake recipient must both sign.
 * The stake recipient is explicit. Creating another Connector on the Channel requires a new salt and ID.
 * CLPR is off by default and requires the network setting {@code clpr.enabled}.
 * This transaction cannot be scheduled.
 */
public class ClprDeleteConnectorTransaction extends ClprTransaction<ClprDeleteConnectorTransaction> {
    private byte @Nullable [] channelId;
    private byte @Nullable [] connectorId;
    private @Nullable AccountId stakeRecipient;

    /**
     * Constructor.
     */
    public ClprDeleteConnectorTransaction() {}

    /**
     * Constructor.
     *
     * @param txs Compound list of transaction id's list of (AccountId, Transaction) records
     * @throws InvalidProtocolBufferException when there is an issue with the protobuf
     */
    ClprDeleteConnectorTransaction(
            LinkedHashMap<TransactionId, LinkedHashMap<AccountId, com.hedera.hashgraph.sdk.proto.Transaction>> txs)
            throws InvalidProtocolBufferException {
        super(txs);
        initFromTransactionBody();
    }

    /**
     * Constructor.
     *
     * @param txBody protobuf TransactionBody
     */
    ClprDeleteConnectorTransaction(TransactionBody txBody) {
        super(txBody);
        initFromTransactionBody();
    }

    /**
     * Returns a copy of the Channel ID.
     *
     * @return the Channel ID, or null when it has not been set
     */
    public byte @Nullable [] getChannelId() {
        return channelId == null ? null : channelId.clone();
    }

    /**
     * Sets the 32-byte Channel ID and copies its bytes.
     *
     * @param channelId the 32-byte Channel ID
     * @return {@code this}
     */
    public ClprDeleteConnectorTransaction setChannelId(byte[] channelId) {
        requireNotFrozen();
        this.channelId = ClprOwnership.requireBytes32(channelId, "channelId");
        return this;
    }

    /**
     * Returns a copy of the Connector ID.
     *
     * @return the Connector ID, or null when it has not been set
     */
    public byte @Nullable [] getConnectorId() {
        return connectorId == null ? null : connectorId.clone();
    }

    /**
     * Sets the 32-byte Connector ID and copies its bytes.
     *
     * @param connectorId the 32-byte Connector ID
     * @return {@code this}
     */
    public ClprDeleteConnectorTransaction setConnectorId(byte[] connectorId) {
        requireNotFrozen();
        this.connectorId = ClprOwnership.requireBytes32(connectorId, "connectorId");
        return this;
    }

    /**
     * Returns the stake recipient.
     *
     * @return the stake recipient, or null when it has not been set
     */
    public @Nullable AccountId getStakeRecipient() {
        return stakeRecipient;
    }

    /**
     * Sets the account that receives the returned stake. This account must sign.
     *
     * @param stakeRecipient the stake recipient
     * @return {@code this}
     */
    public ClprDeleteConnectorTransaction setStakeRecipient(AccountId stakeRecipient) {
        requireNotFrozen();
        this.stakeRecipient = Objects.requireNonNull(stakeRecipient, "stakeRecipient must not be null");
        return this;
    }

    ClprDeleteConnectorTransactionBody.Builder build() {
        var builder = ClprDeleteConnectorTransactionBody.newBuilder();
        if (channelId != null) {
            builder.setChannelId(ByteString.copyFrom(channelId));
        }
        if (connectorId != null) {
            builder.setConnectorId(ByteString.copyFrom(connectorId));
        }
        if (stakeRecipient != null) {
            builder.setStakeRecipient(stakeRecipient.toProtobuf());
        }
        return builder;
    }

    void initFromTransactionBody() {
        var body = sourceTransactionBody.getClprDeleteConnector();
        if (!body.getChannelId().isEmpty()) {
            channelId = ClprOwnership.decodeBytes32(body.getChannelId(), "channelId");
        }
        if (!body.getConnectorId().isEmpty()) {
            connectorId = ClprOwnership.decodeBytes32(body.getConnectorId(), "connectorId");
        }
        if (body.hasStakeRecipient()) {
            stakeRecipient = AccountId.fromProtobuf(body.getStakeRecipient());
        }
    }

    @Override
    Map<String, @Nullable Object> getRequiredFields() {
        var fields = new LinkedHashMap<String, @Nullable Object>();
        fields.put("channelId", channelId);
        fields.put("connectorId", connectorId);
        fields.put("stakeRecipient", stakeRecipient);
        return fields;
    }

    @Override
    void validateChecksums(Client client) throws BadEntityIdException {
        if (stakeRecipient != null) {
            stakeRecipient.validateChecksum(client);
        }
    }

    @Override
    void onFreeze(TransactionBody.Builder bodyBuilder) {
        bodyBuilder.setClprDeleteConnector(build());
    }

    @Override
    MethodDescriptor<com.hedera.hashgraph.sdk.proto.Transaction, TransactionResponse> getMethodDescriptor() {
        return ClprServiceGrpc.getDeleteConnectorMethod();
    }
}
