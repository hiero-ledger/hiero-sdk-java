// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import static com.hedera.hashgraph.sdk.ClprTestSupport.bytes32;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hedera.hashgraph.sdk.proto.ClprGetEndpointManifestResponse;
import com.hedera.hashgraph.sdk.proto.ClprGetLedgerConfigurationResponse;
import com.hedera.hashgraph.sdk.proto.Response;
import com.hedera.hashgraph.sdk.proto.ResponseCodeEnum;
import com.hedera.hashgraph.sdk.proto.ResponseHeader;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import com.hedera.hashgraph.sdk.proto.TransactionResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClprMockTest {
    @Test
    void ledgerConfigurationQueryExecutesWithPayment() throws Exception {
        var requests = new ArrayList<com.hedera.hashgraph.sdk.proto.Query>();
        var response = Response.newBuilder()
                .setClprGetLedgerConfiguration(ClprInfoTest.CONFIGURATION_RESPONSE.toBuilder()
                        .setHeader(ResponseHeader.newBuilder().setNodeTransactionPrecheckCode(ResponseCodeEnum.OK)))
                .build();
        List<Object> node = List.of((Function<Object, Object>) request -> {
            requests.add((com.hedera.hashgraph.sdk.proto.Query) request);
            return response;
        });

        try (var mocker = Mocker.withResponses(List.of(node))) {
            var info = new ClprGetLedgerConfigurationQuery()
                    .setQueryPayment(Hbar.fromTinybars(10))
                    .execute(mocker.client);
            assertThat(info.getChainId()).isEqualTo("hedera-local");
            assertThat(info.getConfigurationStateProof()).containsExactly(0xde, 0xad, 0xbe, 0xef);
        }

        assertThat(requests).hasSize(1);
        assertThat(requests.get(0).hasClprGetLedgerConfiguration()).isTrue();
        assertThat(requests.get(0).getClprGetLedgerConfiguration().getHeader().hasPayment())
                .isTrue();
    }

    @Test
    void endpointManifestQueryExecutes() throws Exception {
        var response = Response.newBuilder()
                .setClprGetEndpointManifest(ClprInfoTest.MANIFEST_RESPONSE.toBuilder()
                        .setHeader(ResponseHeader.newBuilder().setNodeTransactionPrecheckCode(ResponseCodeEnum.OK)))
                .build();

        try (var mocker = Mocker.withResponses(List.of(List.of(response)))) {
            var info = new ClprGetEndpointManifestQuery()
                    .setQueryPayment(Hbar.fromTinybars(10))
                    .execute(mocker.client);
            assertThat(info.getEndpoints()).hasSize(1);
        }
    }

    @Test
    void zeroCostManifestRecoveryKeepsItsFlagThroughAsyncPaymentFlow() throws Exception {
        var requests = new ArrayList<com.hedera.hashgraph.sdk.proto.ClprGetEndpointManifestQuery>();
        Function<Object, Object> answer = request -> {
            var query = ((com.hedera.hashgraph.sdk.proto.Query) request).getClprGetEndpointManifest();
            requests.add(query);
            return Response.newBuilder()
                    .setClprGetEndpointManifest(ClprInfoTest.MANIFEST_RESPONSE.toBuilder()
                            .setHeader(ResponseHeader.newBuilder()
                                    .setResponseType(query.getHeader().getResponseType())
                                    .setNodeTransactionPrecheckCode(ResponseCodeEnum.OK)
                                    .setCost(0)))
                    .build();
        };
        try (var mocker = Mocker.withResponses(List.of(List.of(answer, answer)))) {
            var info = new ClprGetEndpointManifestQuery()
                    .setForManifestRecovery(true)
                    .executeAsync(mocker.client)
                    .get();
            assertThat(info.getEndpoints()).hasSize(1);
        }
        assertThat(requests)
                .hasSize(2)
                .allMatch(com.hedera.hashgraph.sdk.proto.ClprGetEndpointManifestQuery::getForManifestRecovery);
        assertThat(requests.stream()
                        .map(query -> query.getHeader().getResponseType().name()))
                .containsExactly("COST_ANSWER", "ANSWER_ONLY");
    }

    @Test
    void emptyProofIsSuccessfulRead() throws Exception {
        var response = Response.newBuilder()
                .setClprGetEndpointManifest(ClprGetEndpointManifestResponse.newBuilder()
                        .setHeader(ResponseHeader.newBuilder().setNodeTransactionPrecheckCode(ResponseCodeEnum.OK)))
                .build();

        try (var mocker = Mocker.withResponses(List.of(List.of(response)))) {
            var info = new ClprGetEndpointManifestQuery()
                    .setQueryPayment(Hbar.fromTinybars(10))
                    .execute(mocker.client);
            assertThat(info.getManifestStateProof()).isEmpty();
        }
    }

    @Test
    void notEnabledSurfacesAsPrecheckStatus() throws Exception {
        var response = Response.newBuilder()
                .setClprGetLedgerConfiguration(ClprGetLedgerConfigurationResponse.newBuilder()
                        .setHeader(ResponseHeader.newBuilder()
                                .setNodeTransactionPrecheckCode(ResponseCodeEnum.CLPR_NOT_ENABLED)))
                .build();

        try (var mocker = Mocker.withResponses(List.of(List.of(response)))) {
            assertThatThrownBy(() -> new ClprGetLedgerConfigurationQuery()
                            .setQueryPayment(Hbar.fromTinybars(10))
                            .execute(mocker.client))
                    .isInstanceOf(PrecheckStatusException.class)
                    .hasMessageContaining("CLPR_NOT_ENABLED");
        }
    }

    @Test
    void transactionExecutesThroughClprService() throws Exception {
        var bodies = new ArrayList<TransactionBody>();
        List<Object> node = List.of((Function<Object, Object>) request -> {
            try {
                var tx = (com.hedera.hashgraph.sdk.proto.Transaction) request;
                var signed = com.hedera.hashgraph.sdk.proto.SignedTransaction.parseFrom(tx.getSignedTransactionBytes());
                bodies.add(TransactionBody.parseFrom(signed.getBodyBytes()));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return TransactionResponse.newBuilder()
                    .setNodeTransactionPrecheckCode(ResponseCodeEnum.OK)
                    .build();
        });

        try (var mocker = Mocker.withResponses(List.of(node))) {
            var key = ClprTestSupport.TEST_PRIVATE_KEY;
            new ClprCreateConnectorTransaction()
                    .setChannelId(bytes32(1))
                    .setConnectorId(ClprCreateConnectorTransaction.computeConnectorId(key.getPublicKey(), bytes32(2)))
                    .setSalt(bytes32(2))
                    .setIdentityKey(key.getPublicKey())
                    .setConnectorContract(ContractId.fromString("0.0.500"))
                    .setAdminKey(key.getPublicKey())
                    .freezeWith(mocker.client)
                    .sign(key)
                    .execute(mocker.client);
        }

        assertThat(bodies).hasSize(1);
        assertThat(bodies.get(0).getClprCreateConnector().getChannelId().toByteArray())
                .isEqualTo(bytes32(1));
    }

    @Test
    void decodedFrozenBytesWithoutRequiredFieldsAreRejectedBeforeExecuting() throws Exception {
        // Build a frozen body without the required Channel ID, bypassing the builder.
        var unchecked = new ClprCreateChannelTransaction(TransactionBody.newBuilder()
                        .setClprCreateChannel(
                                com.hedera.hashgraph.sdk.proto.ClprCreateChannelTransactionBody.getDefaultInstance())
                        .build())
                .setNodeAccountIds(List.of(AccountId.fromString("0.0.3")))
                .setTransactionId(TransactionId.generate(AccountId.fromString("0.0.1800")));
        var bytes = ((Transaction<?>) unchecked).toBytes();
        var decoded = Transaction.fromBytes(bytes);

        try (var mocker = Mocker.withResponses(List.of(List.of()))) {
            assertThatThrownBy(() -> decoded.execute(mocker.client))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage(
                            "ClprCreateChannelTransaction: 'channelId' must be explicitly set before freezing or executing.");
        }
    }
}
