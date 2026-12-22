// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import static com.hedera.hashgraph.sdk.ClprTestSupport.TEST_PRIVATE_KEY;
import static com.hedera.hashgraph.sdk.ClprTestSupport.bytes32;
import static com.hedera.hashgraph.sdk.ClprTestSupport.prepare;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hedera.hashgraph.sdk.proto.Query;
import com.hedera.hashgraph.sdk.proto.Response;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import io.github.jsonSnapshot.SnapshotMatcher;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ClprCreateTransactionsTest {
    private static final ContractId CONTRACT = ContractId.fromString("1.2.345");
    private static final byte[] CHANNEL_ID = bytes32(1);
    private static final byte[] SALT = bytes32(2);

    @BeforeAll
    static void beforeAll() {
        SnapshotMatcher.start(Snapshot::asJsonString);
    }

    @AfterAll
    static void afterAll() {
        SnapshotMatcher.validateSnapshots();
    }

    @Test
    void channelUsesMatchedPeerInputsAndRoundTripsSignedBytes() throws Exception {
        var original = prepare(new ClprCreateChannelTransaction()
                        .setChannelId(CHANNEL_ID)
                        .setSalt(SALT)
                        .setVerifierContract(CONTRACT)
                        .setPeerVerifier(new byte[] {3})
                        .setConfigProofBytes(new byte[] {4})
                        .setEndpointManifestProofBytes(new byte[] {5}))
                .freeze()
                .sign(TEST_PRIVATE_KEY);
        var decoded = (ClprCreateChannelTransaction) Transaction.fromBytes(original.toBytes());
        assertThat(decoded.toBytes()).isEqualTo(original.toBytes());
        assertThat(decoded.getChannelId()).isEqualTo(CHANNEL_ID);
        assertThat(decoded.getSalt()).isEqualTo(SALT);
        assertThat(decoded.getVerifierContract()).isEqualTo(CONTRACT);
        assertThat(decoded.getPeerVerifier()).containsExactly(3);
        assertThat(decoded.getConfigProofBytes()).containsExactly(4);
        assertThat(decoded.getEndpointManifestProofBytes()).containsExactly(5);
        assertThat(decoded.getSignatures()).isNotEmpty();
        SnapshotMatcher.expect(original.toString()).toMatchSnapshot();
    }

    @Test
    void connectorUsesOrdinaryIdentitySignatureAndExactStake() throws Exception {
        var identityKey = TEST_PRIVATE_KEY.getPublicKey();
        var original = prepare(connector().setLockedStake(Hbar.fromTinybars(Long.MAX_VALUE)))
                .freeze()
                .sign(TEST_PRIVATE_KEY);
        var decoded = (ClprCreateConnectorTransaction) Transaction.fromBytes(original.toBytes());
        assertThat(decoded.toBytes()).isEqualTo(original.toBytes());
        assertThat(decoded.getConnectorContract()).isEqualTo(CONTRACT);
        assertThat(decoded.getIdentityKey()).isEqualTo(identityKey);
        assertThat(decoded.getLockedStake().toTinybars()).isEqualTo(Long.MAX_VALUE);
        assertThat(decoded.getSignatures().values())
                .allSatisfy(map -> assertThat(map).containsKey(identityKey));
        SnapshotMatcher.expect(original.toString()).toMatchSnapshot();

        assertThatThrownBy(() -> connector().setLockedStakeTinybars(-1L)).isInstanceOf(IllegalArgumentException.class);
        var oversized = new ClprCreateConnectorTransaction(TransactionBody.newBuilder()
                .setClprCreateConnector(connector().build().setLockedStake(-1L))
                .build());
        assertThat(Long.toUnsignedString(oversized.getLockedStakeTinybars())).isEqualTo("18446744073709551615");
        assertThatThrownBy(oversized::validateFields)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lockedStake");
    }

    @Test
    void rejectsInvalidAdminKeysWithoutReplacingThePreviousKey() {
        var transaction = connector().setAdminKey(CONTRACT);
        var zero = KeyList.withThreshold(0);
        zero.add(CONTRACT);
        var tooMany = KeyList.withThreshold(2);
        tooMany.add(CONTRACT);
        var cycle = new KeyList();
        cycle.add(cycle);
        for (Key key : new Key[] {
            new KeyList(), KeyList.of(new KeyList()), zero, tooMany, new ContractId(0), new DelegateContractId(0), cycle
        }) {
            assertThatThrownBy(() -> transaction.setAdminKey(key))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("adminKey");
            assertThat(transaction.getAdminKey()).isEqualTo(CONTRACT);
        }
    }

    @Test
    void rejectsInvalidAdminKeysOnDecode() {
        var tooMany = KeyList.withThreshold(2);
        tooMany.add(CONTRACT);
        var malformed = com.hedera.hashgraph.sdk.proto.Key.newBuilder()
                .setContractID(com.hedera.hashgraph.sdk.proto.ContractID.newBuilder()
                        .setEvmAddress(com.google.protobuf.ByteString.copyFrom(new byte[19])))
                .build();
        for (var key : new com.hedera.hashgraph.sdk.proto.Key[] {
            KeyList.of(new KeyList()).toProtobufKey(), tooMany.toProtobufKey(), malformed
        }) {
            var body = TransactionBody.newBuilder()
                    .setClprCreateConnector(connector().build().setAdminKey(key))
                    .build();
            assertThatThrownBy(() -> new ClprCreateConnectorTransaction(body))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("adminKey");
        }
    }

    @Test
    void acceptsSharedAdminKeyListsAndValidThresholds() {
        var shared = KeyList.of(CONTRACT);
        var key = KeyList.withThreshold(2);
        key.add(shared);
        key.add(shared);
        var body = TransactionBody.newBuilder()
                .setClprCreateConnector(connector().setAdminKey(key).build())
                .build();
        assertThat(new ClprCreateConnectorTransaction(body).getAdminKey().toBytes())
                .isEqualTo(key.toBytes());
    }

    @Test
    void snapshotsNestedAdminKeys() {
        var inner = KeyList.of(TEST_PRIVATE_KEY);
        var keys = KeyList.of(inner);
        var expected = keys.toBytes();
        var tx = connector().setAdminKey(keys);
        inner.clear();
        assertThat(tx.getAdminKey().toBytes()).isEqualTo(expected);
        ((KeyList) tx.getAdminKey()).clear();
        assertThat(tx.build().getAdminKey().toByteArray()).isEqualTo(expected);
    }

    @Test
    void rejectsMalformedDecodedIds() {
        var body = TransactionBody.newBuilder()
                .setClprCreateConnector(
                        connector().build().setChannelId(com.google.protobuf.ByteString.copyFrom(new byte[31])))
                .build();
        assertThatThrownBy(() -> new ClprCreateConnectorTransaction(body).validateFields())
                .hasMessageContaining("channelId");
    }

    @Test
    void validatesRequiredPeerConfigAndConnectorIdentity() {
        assertThatThrownBy(() -> prepare(new ClprCreateChannelTransaction()
                                .setChannelId(CHANNEL_ID)
                                .setSalt(SALT)
                                .setVerifierContract(CONTRACT))
                        .freeze())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("configProofBytes");
        assertThatThrownBy(() -> new ClprCreateChannelTransaction().setSalt(new byte[31]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prepare(connector().setConnectorId(bytes32(3))).freeze())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("identity key and salt");
        assertThatThrownBy(() -> connector().setLockedStake(Hbar.fromTinybars(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> connector().schedule()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void usesPinnedWireNumbersAndServiceMethods() {
        assertThat(TransactionBody.DataCase.CLPRCREATECHANNEL.getNumber()).isEqualTo(94);
        assertThat(TransactionBody.DataCase.CLPRCREATECONNECTOR.getNumber()).isEqualTo(88);
        assertThat(TransactionBody.DataCase.CLPRDELETECHANNEL.getNumber()).isEqualTo(85);
        assertThat(TransactionBody.DataCase.CLPRDELETECONNECTOR.getNumber()).isEqualTo(89);
        assertThat(TransactionBody.DataCase.CLPRSUBMITBUNDLE.getNumber()).isEqualTo(86);
        assertThat(Query.QueryCase.CLPRGETLEDGERCONFIGURATION.getNumber()).isEqualTo(59);
        assertThat(Query.QueryCase.CLPRGETENDPOINTMANIFEST.getNumber()).isEqualTo(60);
        assertThat(Response.ResponseCase.CLPRGETLEDGERCONFIGURATION.getNumber()).isEqualTo(159);
        assertThat(Response.ResponseCase.CLPRGETENDPOINTMANIFEST.getNumber()).isEqualTo(160);
        assertThat(RequestType.CLPR_CREATE_CHANNEL.code.getNumber()).isEqualTo(131);
        assertThat(RequestType.CLPR_CREATE_CONNECTOR.code.getNumber()).isEqualTo(124);
        assertThat(RequestType.CLPR_DELETE_CHANNEL.code.getNumber()).isEqualTo(120);
        assertThat(RequestType.CLPR_DELETE_CONNECTOR.code.getNumber()).isEqualTo(125);
        assertThat(RequestType.CLPR_SUBMIT_BUNDLE.code.getNumber()).isEqualTo(122);
        assertThat(RequestType.CLPR_GET_ENDPOINT_MANIFEST.code.getNumber()).isEqualTo(128);
        assertThat(RequestType.CLPR_GET_LEDGER_CONFIGURATION.code.getNumber()).isEqualTo(121);
        assertThat(Status.fromResponseCode(547)).isEqualTo(Status.CLPR_CHANNEL_NOT_FOUND);
        assertThat(Status.fromResponseCode(555)).isEqualTo(Status.CLPR_CONNECTOR_NOT_FOUND);

        assertThat(new ClprCreateChannelTransaction().getMethodDescriptor().getFullMethodName())
                .endsWith("/createChannel");
        assertThat(new ClprCreateConnectorTransaction().getMethodDescriptor().getFullMethodName())
                .endsWith("/createConnector");
        assertThat(new ClprDeleteChannelTransaction().getMethodDescriptor().getFullMethodName())
                .endsWith("/deleteChannel");
        assertThat(new ClprDeleteConnectorTransaction().getMethodDescriptor().getFullMethodName())
                .endsWith("/deleteConnector");
        assertThat(new ClprSubmitBundleTransaction().getMethodDescriptor().getFullMethodName())
                .endsWith("/submitBundle");
        assertThat(new ClprGetLedgerConfigurationQuery().getMethodDescriptor().getFullMethodName())
                .endsWith("/getLedgerConfiguration");
        assertThat(new ClprGetEndpointManifestQuery().getMethodDescriptor().getFullMethodName())
                .endsWith("/getEndpointManifest");
    }

    private static ClprCreateConnectorTransaction connector() {
        var identityKey = TEST_PRIVATE_KEY.getPublicKey();
        return new ClprCreateConnectorTransaction()
                .setChannelId(CHANNEL_ID)
                .setConnectorId(ClprCreateConnectorTransaction.computeConnectorId(identityKey, SALT))
                .setIdentityKey(identityKey)
                .setSalt(SALT)
                .setConnectorContract(CONTRACT)
                .setAdminKey(identityKey);
    }
}
