// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.hedera.hashgraph.sdk.proto.ClprCreateConnectorTransactionBody;
import com.hedera.hashgraph.sdk.proto.ClprServiceGrpc;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import com.hedera.hashgraph.sdk.proto.TransactionResponse;
import io.grpc.MethodDescriptor;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Creates a reusable CLPR Connector on an existing Channel.
 * Sign the frozen transaction with the private key corresponding to the identity key.
 * The payer funds the locked stake and the admin key authorizes future deletion.
 * CLPR must be enabled on the network. This transaction cannot be scheduled.
 */
public class ClprCreateConnectorTransaction extends ClprTransaction<ClprCreateConnectorTransaction> {
    private byte @Nullable [] channelId;
    private byte @Nullable [] connectorId;
    private byte @Nullable [] salt;
    private @Nullable ContractId connectorContract;
    private com.hedera.hashgraph.sdk.proto.@Nullable Key adminKey;
    private long lockedStakeTinybars;
    private @Nullable PublicKey identityKey;

    /**
     * Constructor.
     */
    public ClprCreateConnectorTransaction() {}

    /**
     * Constructor.
     *
     * @param txs Compound list of transaction id's list of (AccountId, Transaction) records
     * @throws InvalidProtocolBufferException when there is an issue with the protobuf
     */
    ClprCreateConnectorTransaction(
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
    ClprCreateConnectorTransaction(TransactionBody txBody) {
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
    public ClprCreateConnectorTransaction setChannelId(byte[] channelId) {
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
     * Sets and copies the 32-byte Connector ID.
     *
     * @param connectorId the 32-byte Connector ID
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setConnectorId(byte[] connectorId) {
        requireNotFrozen();
        this.connectorId = ClprOwnership.requireBytes32(connectorId, "connectorId");
        return this;
    }

    /**
     * Returns a copy of the salt.
     *
     * @return the salt, or null when it has not been set
     */
    public byte @Nullable [] getSalt() {
        return salt == null ? null : salt.clone();
    }

    /**
     * Sets and copies the 32-byte salt.
     *
     * @param salt the 32-byte salt
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setSalt(byte[] salt) {
        requireNotFrozen();
        this.salt = ClprOwnership.requireBytes32(salt, "salt");
        return this;
    }

    /**
     * Derives the Connector ID as Keccak-256 of the canonical identity key followed by the salt.
     *
     * @param identityKey the Ed25519 or secp256k1 identity key
     * @param salt the 32-byte Connector salt
     * @return the 32-byte Connector ID
     */
    public static byte[] computeConnectorId(PublicKey identityKey, byte[] salt) {
        return ClprOwnership.hash(
                ClprOwnership.encodePublicKey(identityKey), ClprOwnership.requireBytes32(salt, "salt"));
    }

    /** @return the public identity key, or null when unset */
    public @Nullable PublicKey getIdentityKey() {
        return identityKey;
    }

    /**
     * Sets the public identity key used to derive the Connector ID.
     *
     * @param identityKey the Ed25519 or secp256k1 identity key
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setIdentityKey(PublicKey identityKey) {
        requireNotFrozen();
        this.identityKey = Objects.requireNonNull(identityKey);
        return this;
    }

    /**
     * Returns the Connector authorization contract.
     *
     * @return the Connector contract, or null when it has not been set
     */
    public @Nullable ContractId getConnectorContract() {
        return connectorContract;
    }

    /**
     * Sets the local Connector authorization contract.
     *
     * @param connectorContract the Connector contract
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setConnectorContract(ContractId connectorContract) {
        requireNotFrozen();
        this.connectorContract = Objects.requireNonNull(connectorContract, "connectorContract must not be null");
        return this;
    }

    /**
     * Returns the administrative key.
     *
     * @return the admin key, or null when it has not been set
     */
    public @Nullable Key getAdminKey() {
        return adminKey == null ? null : Key.fromProtobufKey(adminKey);
    }

    /**
     * Sets the administrative key required for future deletion.
     * Supports every SDK key, including threshold keys and key lists.
     *
     * @param adminKey the admin key
     * @throws IllegalArgumentException if a key list, threshold or contract ID is invalid
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setAdminKey(Key adminKey) {
        requireNotFrozen();
        Objects.requireNonNull(adminKey, "adminKey must not be null");
        validateAdminKey(adminKey);
        this.adminKey = adminKey.toProtobufKey();
        return this;
    }

    private static void validateAdminKey(@Nullable Key key) {
        validateAdminKey(key, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static void validateAdminKey(@Nullable Key key, Set<KeyList> path) {
        if (key == null) {
            throw new IllegalArgumentException("adminKey contains a missing key");
        }
        if (key instanceof ContractId id) {
            if (id.evmAddress == null ? id.num <= 0 : id.evmAddress.length != 20) {
                throw new IllegalArgumentException("adminKey contains an invalid contract ID");
            }
        } else if (key instanceof KeyList list) {
            if (list.isEmpty() || !path.add(list)) {
                throw new IllegalArgumentException("adminKey contains an empty or cyclic list");
            }
            var threshold = list.getThreshold();
            if (threshold != null && (threshold < 1 || threshold > list.size())) {
                throw new IllegalArgumentException("adminKey contains an invalid threshold");
            }
            for (var child : list) {
                validateAdminKey(child, path);
            }
            // Shared sublists are valid when they do not form a cycle.
            path.remove(list);
        }
    }

    /**
     * Returns the locked stake as an Hbar amount.
     *
     * @return the locked stake
     * @throws ArithmeticException if the decoded amount exceeds the signed Hbar range
     */
    public Hbar getLockedStake() {
        if (lockedStakeTinybars < 0) {
            throw new ArithmeticException("locked stake exceeds the signed Hbar range");
        }
        return Hbar.fromTinybars(lockedStakeTinybars);
    }

    /**
     * Returns the locked stake in tinybars using all 64 unsigned bits.
     *
     * @return the raw uint64 value
     */
    public long getLockedStakeTinybars() {
        return lockedStakeTinybars;
    }

    /**
     * Sets the payer-funded stake.
     *
     * @param lockedStake the nonnegative locked stake
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setLockedStake(Hbar lockedStake) {
        return setLockedStakeTinybars(lockedStake.toTinybars());
    }

    /**
     * Sets the payer-funded stake in whole tinybars.
     *
     * @param lockedStakeTinybars a nonnegative amount in the signed Hbar range
     * @return {@code this}
     */
    public ClprCreateConnectorTransaction setLockedStakeTinybars(long lockedStakeTinybars) {
        requireNotFrozen();
        if (lockedStakeTinybars < 0) {
            throw new IllegalArgumentException("lockedStake must be nonnegative");
        }
        this.lockedStakeTinybars = lockedStakeTinybars;
        return this;
    }

    ClprCreateConnectorTransactionBody.Builder build() {
        var builder = ClprCreateConnectorTransactionBody.newBuilder().setLockedStake(lockedStakeTinybars);
        if (channelId != null) {
            builder.setChannelId(ByteString.copyFrom(channelId));
        }
        if (connectorId != null) {
            builder.setConnectorId(ByteString.copyFrom(connectorId));
        }
        if (salt != null) {
            builder.setSalt(ByteString.copyFrom(salt));
        }
        if (connectorContract != null) {
            builder.setConnectorContract(connectorContract.toProtobuf());
        }
        if (adminKey != null) {
            builder.setAdminKey(adminKey);
        }
        if (identityKey != null) {
            builder.setIdentityKey(identityKey.toProtobufKey());
        }
        return builder;
    }

    void initFromTransactionBody() {
        var body = sourceTransactionBody.getClprCreateConnector();
        if (!body.getChannelId().isEmpty()) {
            channelId = ClprOwnership.decodeBytes32(body.getChannelId(), "channelId");
        }
        if (!body.getConnectorId().isEmpty()) {
            connectorId = ClprOwnership.decodeBytes32(body.getConnectorId(), "connectorId");
        }
        if (!body.getSalt().isEmpty()) {
            salt = ClprOwnership.decodeBytes32(body.getSalt(), "salt");
        }
        if (body.hasConnectorContract()) {
            connectorContract = ContractId.fromProtobuf(body.getConnectorContract());
        }
        if (body.hasAdminKey()) {
            validateAdminKey(Key.fromProtobufKey(body.getAdminKey()));
            adminKey = body.getAdminKey();
        }
        lockedStakeTinybars = body.getLockedStake();
        if (body.hasIdentityKey() && Key.fromProtobufKey(body.getIdentityKey()) instanceof PublicKey key) {
            identityKey = key;
        }
    }

    @Override
    Map<String, @Nullable Object> getRequiredFields() {
        var fields = new LinkedHashMap<String, @Nullable Object>();
        fields.put("channelId", channelId);
        fields.put("connectorId", connectorId);
        fields.put("salt", salt);
        fields.put("adminKey", adminKey);
        fields.put("connectorContract", connectorContract);
        fields.put("identityKey", identityKey);
        return fields;
    }

    @Override
    void validateFields() {
        super.validateFields();
        if (lockedStakeTinybars < 0) {
            throw new IllegalStateException("lockedStake exceeds the signed Hbar range");
        }
        var expectedId = computeConnectorId(Objects.requireNonNull(identityKey), Objects.requireNonNull(salt));
        if (!Arrays.equals(expectedId, connectorId)) {
            throw new IllegalStateException("connectorId must match the identity key and salt");
        }
    }

    @Override
    void validateChecksums(Client client) throws BadEntityIdException {
        if (connectorContract != null) {
            connectorContract.validateChecksum(client);
        }
    }

    @Override
    void onFreeze(TransactionBody.Builder bodyBuilder) {
        bodyBuilder.setClprCreateConnector(build());
    }

    @Override
    MethodDescriptor<com.hedera.hashgraph.sdk.proto.Transaction, TransactionResponse> getMethodDescriptor() {
        return ClprServiceGrpc.getCreateConnectorMethod();
    }
}
