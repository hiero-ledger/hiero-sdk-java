// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.hedera.hashgraph.sdk.proto.ClprCreateChannelTransactionBody;
import com.hedera.hashgraph.sdk.proto.ClprServiceGrpc;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import com.hedera.hashgraph.sdk.proto.TransactionResponse;
import io.grpc.MethodDescriptor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Creates a CLPR Channel with a local verifier and matching proofs from the peer ledger.
 * The verifier interprets the opaque proof bytes and the peer verifier address.
 * CLPR must be enabled on the network. This transaction cannot be scheduled.
 */
public class ClprCreateChannelTransaction extends ClprTransaction<ClprCreateChannelTransaction> {
    private byte @Nullable [] channelId;
    private @Nullable ContractId verifierContract;
    private byte[] configProofBytes = new byte[0];
    private byte[] endpointManifestProofBytes = new byte[0];
    private byte @Nullable [] salt;
    private byte[] peerVerifier = new byte[0];

    /**
     * Constructor.
     */
    public ClprCreateChannelTransaction() {}

    /**
     * Constructor.
     *
     * @param txs Compound list of transaction id's list of (AccountId, Transaction) records
     * @throws InvalidProtocolBufferException when there is an issue with the protobuf
     */
    ClprCreateChannelTransaction(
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
    ClprCreateChannelTransaction(TransactionBody txBody) {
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
     * Sets and copies the 32-byte Channel ID.
     *
     * @param channelId the 32-byte Channel ID
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setChannelId(byte[] channelId) {
        requireNotFrozen();
        this.channelId = ClprOwnership.requireBytes32(channelId, "channelId");
        return this;
    }

    /** @return a copy of the 32-byte salt, or null when unset */
    public byte @Nullable [] getSalt() {
        return salt == null ? null : salt.clone();
    }

    /**
     * Sets the 32-byte Channel salt.
     *
     * @param salt the salt used with the peer deployment
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setSalt(byte[] salt) {
        requireNotFrozen();
        this.salt = ClprOwnership.requireBytes32(salt, "salt");
        return this;
    }

    /** @return a copy of the peer verifier address bytes */
    public byte[] getPeerVerifier() {
        return peerVerifier.clone();
    }

    /**
     * Sets the verifier address on the peer ledger in that ledger's format.
     *
     * @param peerVerifier the peer verifier address
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setPeerVerifier(byte[] peerVerifier) {
        requireNotFrozen();
        this.peerVerifier = Objects.requireNonNull(peerVerifier).clone();
        return this;
    }

    /**
     * Returns the verifier contract.
     *
     * @return the verifier contract, or null when it has not been set
     */
    public @Nullable ContractId getVerifierContract() {
        return verifierContract;
    }

    /**
     * Sets the verifier contract. The SDK does not interpret its proof format.
     *
     * @param verifierContract the verifier contract
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setVerifierContract(ContractId verifierContract) {
        requireNotFrozen();
        this.verifierContract = Objects.requireNonNull(verifierContract, "verifierContract must not be null");
        return this;
    }

    /**
     * Returns a copy of the opaque configuration proof bytes.
     *
     * @return the configuration proof bytes
     */
    public byte[] getConfigProofBytes() {
        return configProofBytes.clone();
    }

    /**
     * Sets and copies the opaque configuration proof bytes.
     *
     * @param configProofBytes the configuration proof bytes
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setConfigProofBytes(byte[] configProofBytes) {
        requireNotFrozen();
        this.configProofBytes = Objects.requireNonNull(configProofBytes, "configProofBytes must not be null")
                .clone();
        return this;
    }

    /**
     * Returns a copy of the opaque endpoint manifest proof bytes.
     *
     * @return the endpoint manifest proof bytes
     */
    public byte[] getEndpointManifestProofBytes() {
        return endpointManifestProofBytes.clone();
    }

    /**
     * Sets and copies the opaque endpoint manifest proof bytes.
     *
     * @param endpointManifestProofBytes the endpoint manifest proof bytes
     * @return {@code this}
     */
    public ClprCreateChannelTransaction setEndpointManifestProofBytes(byte[] endpointManifestProofBytes) {
        requireNotFrozen();
        this.endpointManifestProofBytes = Objects.requireNonNull(
                        endpointManifestProofBytes, "endpointManifestProofBytes must not be null")
                .clone();
        return this;
    }

    ClprCreateChannelTransactionBody.Builder build() {
        var builder = ClprCreateChannelTransactionBody.newBuilder()
                .setConfigProofBytes(ByteString.copyFrom(configProofBytes))
                .setEndpointManifestProofBytes(ByteString.copyFrom(endpointManifestProofBytes));
        if (channelId != null) {
            builder.setChannelId(ByteString.copyFrom(channelId));
        }
        if (verifierContract != null) {
            builder.setVerifierContract(verifierContract.toProtobuf());
        }
        if (salt != null) {
            builder.setSalt(ByteString.copyFrom(salt));
        }
        builder.setPeerVerifier(ByteString.copyFrom(peerVerifier));
        return builder;
    }

    void initFromTransactionBody() {
        var body = sourceTransactionBody.getClprCreateChannel();
        if (!body.getChannelId().isEmpty()) {
            channelId = ClprOwnership.decodeBytes32(body.getChannelId(), "channelId");
        }
        if (body.hasVerifierContract()) {
            verifierContract = ContractId.fromProtobuf(body.getVerifierContract());
        }
        configProofBytes = body.getConfigProofBytes().toByteArray();
        endpointManifestProofBytes = body.getEndpointManifestProofBytes().toByteArray();
        salt = body.getSalt().isEmpty() ? null : ClprOwnership.decodeBytes32(body.getSalt(), "salt");
        peerVerifier = body.getPeerVerifier().toByteArray();
    }

    @Override
    Map<String, @Nullable Object> getRequiredFields() {
        var fields = new LinkedHashMap<String, @Nullable Object>();
        fields.put("channelId", channelId);
        fields.put("salt", salt);
        fields.put("verifierContract", verifierContract);
        fields.put("configProofBytes", configProofBytes.length == 0 ? null : configProofBytes);
        return fields;
    }

    @Override
    void validateChecksums(Client client) throws BadEntityIdException {
        if (verifierContract != null) {
            verifierContract.validateChecksum(client);
        }
    }

    @Override
    void onFreeze(TransactionBody.Builder bodyBuilder) {
        bodyBuilder.setClprCreateChannel(build());
    }

    @Override
    MethodDescriptor<com.hedera.hashgraph.sdk.proto.Transaction, TransactionResponse> getMethodDescriptor() {
        return ClprServiceGrpc.getCreateChannelMethod();
    }
}
