// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.protobuf.ByteString;
import com.hedera.hashgraph.sdk.AccountId;
import com.hedera.hashgraph.sdk.Client;
import com.hedera.hashgraph.sdk.HttpResponse;
import com.hedera.hashgraph.sdk.HttpTransport;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.sdk.proto.ClprEndpoint;
import com.hedera.hashgraph.sdk.proto.ClprEndpointManifest;
import com.hedera.hashgraph.sdk.proto.ClprGetEndpointManifestResponse;
import com.hedera.hashgraph.sdk.proto.ClprGetLedgerConfigurationResponse;
import com.hedera.hashgraph.sdk.proto.ClprLedgerConfiguration;
import com.hedera.hashgraph.sdk.proto.ClprServiceEndpoint;
import com.hedera.hashgraph.sdk.proto.ClprServiceGrpc;
import com.hedera.hashgraph.sdk.proto.ClprThrottles;
import com.hedera.hashgraph.sdk.proto.Query;
import com.hedera.hashgraph.sdk.proto.QueryHeader;
import com.hedera.hashgraph.sdk.proto.Response;
import com.hedera.hashgraph.sdk.proto.ResponseHeader;
import com.hedera.hashgraph.sdk.proto.ResponseType;
import com.hedera.hashgraph.sdk.proto.SignedTransaction;
import com.hedera.hashgraph.sdk.proto.Timestamp;
import com.hedera.hashgraph.sdk.proto.TransactionBody;
import com.thetransactioncompany.jsonrpc2.JSONRPC2Request;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

@EnabledIfSystemProperty(named = "clprFixtureDir", matches = ".+")
class ClprSharedFixturesTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SESSION = "clpr-fixture";
    private static final PrivateKey PAYER = PrivateKey.fromString(
            "302e020100300506032b657004220420db484b828e64b2d8f12ce3c0a0e93a0b8cce7af1bb8f39c97732394482538e10");

    @TestFactory
    List<DynamicTest> sharedCases() throws Exception {
        var dir = Path.of(System.getProperty("clprFixtureDir"));
        var proof = JSON.readTree(dir.resolve("proof-queries.json").toFile());
        var mirror = JSON.readTree(dir.resolve("mirror-lookups.json").toFile());
        var tests = new ArrayList<DynamicTest>();
        proof.get("cases")
                .forEach(test -> tests.add(DynamicTest.dynamicTest(
                        test.get("id").asText(), () -> runProofCase(test, proof.get("answers")))));
        mirror.get("cases")
                .forEach(
                        test -> tests.add(DynamicTest.dynamicTest(test.get("id").asText(), () -> runMirrorCase(test))));
        return tests;
    }

    private static void runProofCase(JsonNode test, JsonNode answers) throws Exception {
        var steps = test.get("hapiResponses").elements();
        var requests = new ArrayList<QueryHeader>();
        var recoveries = new ArrayList<Boolean>();
        var rpcs = new ArrayList<String>();
        var name = InProcessServerBuilder.generateName();
        var server = InProcessServerBuilder.forName(name)
                .directExecutor()
                .addService(new ClprServiceGrpc.ClprServiceImplBase() {
                    @Override
                    public void getLedgerConfiguration(Query request, StreamObserver<Response> observer) {
                        rpcs.add("getClprLedgerConfiguration");
                        requests.add(request.getClprGetLedgerConfiguration().getHeader());
                        observer.onNext(proofResponse(steps.next(), answers, false));
                        observer.onCompleted();
                    }

                    @Override
                    public void getEndpointManifest(Query request, StreamObserver<Response> observer) {
                        rpcs.add("getClprEndpointManifest");
                        var query = request.getClprGetEndpointManifest();
                        requests.add(query.getHeader());
                        recoveries.add(query.getForManifestRecovery());
                        observer.onNext(proofResponse(steps.next(), answers, true));
                        observer.onCompleted();
                    }
                })
                .build()
                .start();

        try (var client = Client.forNetwork(Map.of("in-process:" + name, new AccountId(0, 0, 3)))
                .setOperator(new AccountId(0, 0, 1800), PAYER)
                .setRequestTimeout(Duration.ofSeconds(3))) {
            var response = dispatch(test, client);
            var expected = test.get("expected");
            if (expected.has("error")) {
                assertError(expected.get("error"), response);
            } else {
                var result = expected.get("result");
                var answer = answers.get(result.get("answer").asText());
                var expectedResult = (ObjectNode) answer.get("jsonRpcResult").deepCopy();
                expectedResult.put(
                        answer.get("proofField").asText(),
                        result.get("proofHex").asText());
                assertEquals(expectedResult, response.get("result"), response.toString());
                assertPayment(expected.get("payment"), requests.getLast());
            }
            assertEquals(
                    expected.get("requests").valueStream().map(JsonNode::asText).toList(),
                    requests.stream()
                            .map(header -> header.getResponseType().name())
                            .toList());
            assertTrue(rpcs.stream().allMatch(test.get("method").asText()::equals));
            if (!recoveries.isEmpty()) {
                var recovery = test.get("params").path("forManifestRecovery").asBoolean();
                assertEquals(java.util.Collections.nCopies(requests.size(), recovery), recoveries);
            }
            assertTrue(!steps.hasNext(), "all scripted HAPI responses must be consumed");
        } finally {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private static void assertPayment(JsonNode payment, QueryHeader header) throws Exception {
        var transaction = header.getPayment();
        if (!header.hasPayment()) {
            assertEquals("0", payment.path("tinybars").asText());
            return;
        }
        var signed = SignedTransaction.parseFrom(transaction.getSignedTransactionBytes());
        var transfer = TransactionBody.parseFrom(signed.getBodyBytes()).getCryptoTransfer();
        var paid = transfer.getTransfers().getAccountAmountsList().stream()
                .mapToLong(amount -> Math.max(0, amount.getAmount()))
                .sum();
        if (payment.has("atLeastTinybars")) {
            assertTrue(paid >= payment.get("atLeastTinybars").asLong());
        } else {
            assertEquals(payment.get("tinybars").asLong(), paid);
        }
        if (payment.path("signed").asBoolean()) {
            assertEquals(1, signed.getSigMap().getSigPairCount());
            assertTrue(PAYER.getPublicKey()
                    .verify(
                            signed.getBodyBytes().toByteArray(),
                            signed.getSigMap().getSigPair(0).getEd25519().toByteArray()));
        }
    }

    private static Response proofResponse(JsonNode step, JsonNode answers, boolean manifest) {
        var header = ResponseHeader.newBuilder()
                .setResponseType(ResponseType.valueOf(step.get("responseType").asText()))
                .setCost(step.path("costTinybars").asLong());
        var proof = ByteString.fromHex(step.path("proofHex").asText());
        var body = answers.path(step.path("answer").asText()).path("protobufResponse");
        var response = Response.newBuilder();
        if (manifest) {
            var result = ClprGetEndpointManifestResponse.newBuilder().setHeader(header);
            if (body.has("manifest")) {
                var value = body.get("manifest");
                var config = ClprEndpointManifest.newBuilder()
                        .setVersion(unsigned(value, "version"))
                        .setServiceAddress(bytes(value, "serviceAddress"));
                value.get("endpoints").forEach(endpoint -> {
                    var service = endpoint.get("serviceEndpoint");
                    config.addEndpoints(ClprEndpoint.newBuilder()
                            .setServiceEndpoint(ClprServiceEndpoint.newBuilder()
                                    .setIpAddress(service.get("ipAddress").asText())
                                    .setPort(service.get("port").asInt()))
                            .setTlsCertificate(bytes(endpoint, "tlsCertificate"))
                            .setAccountId(bytes(endpoint, "accountId")));
                });
                result.setManifest(config).setManifestStateProof(proof);
            }
            return response.setClprGetEndpointManifest(result).build();
        }
        var result = ClprGetLedgerConfigurationResponse.newBuilder().setHeader(header);
        if (body.has("configuration")) {
            var config = body.get("configuration");
            var limits = config.get("throttles");
            var timestamp = config.get("timestamp");
            result.setConfiguration(ClprLedgerConfiguration.newBuilder()
                            .setProtocolVersion(config.get("protocolVersion").asInt())
                            .setChainId(config.get("chainId").asText())
                            .setServiceAddress(bytes(config, "serviceAddress"))
                            .setTimestamp(Timestamp.newBuilder()
                                    .setSeconds(timestamp.get("seconds").asLong())
                                    .setNanos(timestamp.get("nanos").asInt()))
                            .setThrottles(ClprThrottles.newBuilder()
                                    .setMaxMessagesPerBundle(
                                            limits.get("maxMessagesPerBundle").asInt())
                                    .setMaxMessagePayloadBytes(
                                            limits.get("maxMessagePayloadBytes").asInt())
                                    .setMaxQueueDepth(
                                            limits.get("maxQueueDepth").asInt())
                                    .setMaxGasPerMessage(unsigned(limits, "maxGasPerMessage"))
                                    .setMaxSyncBytes(unsigned(limits, "maxSyncBytes"))
                                    .setMaxLocalEndpoints(
                                            limits.get("maxLocalEndpoints").asInt())
                                    .setMaxPeerEndpoints(
                                            limits.get("maxPeerEndpoints").asInt()))
                            .setInitialTrustAnchor(bytes(config, "initialTrustAnchor"))
                            .setInitialTrustAnchorId(bytes(config, "initialTrustAnchorId")))
                    .setConfigurationStateProof(proof);
        }
        return response.setClprGetLedgerConfiguration(result).build();
    }

    private static void runMirrorCase(JsonNode test) throws Exception {
        var http = test.get("http");
        var requests = new ArrayList<String>();
        var transport = mock(HttpTransport.class);
        when(transport.roundTrip(any(), any())).thenAnswer(invocation -> {
            com.hedera.hashgraph.sdk.HttpRequest request = invocation.getArgument(0);
            var url = URI.create(request.getUrl());
            requests.add(request.getMethod() + " " + url.getRawPath() + "?" + url.getRawQuery());
            var fixtureResponse = http.get("response");
            return CompletableFuture.completedFuture(HttpResponse.create(
                    fixtureResponse.get("status").asInt(),
                    JSON.writeValueAsBytes(fixtureResponse.get("body")),
                    Map.of()));
        });
        try (var client = Client.forNetwork(Map.of("127.0.0.1:1", new AccountId(0, 0, 3)))) {
            client.setMirrorNetwork(List.of("127.0.0.1:1"));
            client.setMirrorNodeHttpConfig(client.getMirrorNodeHttpConfig().withTransport(transport));
            var response = dispatch(test, client);
            var expected = test.get("expected");
            if (expected.has("error")) {
                assertError(expected.get("error"), response);
            } else {
                assertEquals(expected.get("result"), response.get("result"), response.toString());
            }
            if (http == null || http.isNull()) {
                assertTrue(requests.isEmpty());
            } else {
                assertEquals(
                        List.of(http.get("method").asText() + " "
                                + http.get("target").asText()),
                        requests);
            }
        }
    }

    private static void assertError(JsonNode expected, JsonNode response) {
        var actual = response.get("error");
        assertNotNull(actual, response.toString());
        assertEquals(expected.get("code"), actual.get("code"));
        if (expected.has("data")) {
            assertEquals(expected.get("data").get("status"), actual.get("data").get("status"));
        }
    }

    private static JsonNode dispatch(JsonNode test, Client client) throws Exception {
        var sdk = mock(SdkService.class);
        when(sdk.getClient(SESSION)).thenReturn(client);
        Map<String, Object> params = JSON.convertValue(test.get("params"), new TypeReference<>() {});
        params.put("sessionId", SESSION);
        var request = new JSONRPC2Request(
                test.get("method").asText(), params, test.get("id").asText());
        return JSON.readTree(new ClprService(sdk).process(request, null).toJSONString());
    }

    private static long unsigned(JsonNode node, String name) {
        return Long.parseUnsignedLong(node.get(name).asText());
    }

    private static ByteString bytes(JsonNode node, String name) {
        return ByteString.fromHex(node.get(name).asText());
    }
}
