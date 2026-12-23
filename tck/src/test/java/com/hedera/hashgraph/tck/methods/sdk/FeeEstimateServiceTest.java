// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hedera.hashgraph.sdk.Cancellation;
import com.hedera.hashgraph.sdk.HttpRequest;
import com.hedera.hashgraph.sdk.HttpResponse;
import com.hedera.hashgraph.sdk.HttpTransport;
import com.hedera.hashgraph.sdk.MirrorNodeHttpConfig;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.tck.methods.sdk.param.BaseParams;
import com.hedera.hashgraph.tck.methods.sdk.param.SetupParams;
import com.thetransactioncompany.jsonrpc2.JSONRPC2Request;
import com.thetransactioncompany.jsonrpc2.JSONRPC2Response;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FeeEstimateServiceTest {
    private final SdkService sdk = new SdkService();
    private final FeeEstimateService service = new FeeEstimateService(sdk);
    private final List<HttpRequest> requests = new ArrayList<>();
    private final String key = PrivateKey.generateED25519().toString();

    @BeforeEach
    void setup() throws Exception {
        sdk.setup(SetupParams.parse(Map.of(
                "operatorAccountId",
                "0.0.2",
                "operatorPrivateKey",
                key,
                "sessionId",
                "test",
                "nodeIp",
                "127.0.0.1:50211",
                "nodeAccountId",
                "0.0.3",
                "mirrorNetworkIp",
                "127.0.0.1:5600")));
        sdk.getClient("test")
                .setMirrorNodeHttpConfig(MirrorNodeHttpConfig.defaults().withTransport(new HttpTransport() {
                    @Override
                    public CompletionStage<HttpResponse> roundTrip(HttpRequest request, Cancellation cancellation) {
                        requests.add(request);
                        String body = """
                        {"high_volume_multiplier":1,"network":{"multiplier":2,"subtotal":24},
                        "node":{"base":10,"extras":[{"name":"Keys","included":0,"charged":1,"count":1,"fee_per_unit":2,"subtotal":2}]},
                        "service":{"base":5},"total":41}
                        """;
                        return CompletableFuture.completedFuture(
                                HttpResponse.create(200, body.getBytes(StandardCharsets.UTF_8), Map.of()));
                    }

                    @Override
                    public void close(Duration timeout) {}
                }));
    }

    @AfterEach
    void reset() throws Exception {
        sdk.reset(new BaseParams("test"));
    }

    private JSONRPC2Response request(String fields) throws Exception {
        var request = JSONRPC2Request.parse("""
                {"jsonrpc":"2.0","id":1,"method":"executeFeeEstimateQuery","params":{"sessionId":"test",%s}}
                """.formatted(fields));
        return service.process(request, null);
    }

    @Test
    void estimatesSupportedTransactionsWithoutSubmitting() throws Exception {
        var transactions = Map.of(
                "AccountCreate",
                "{}",
                "TransferCrypto",
                """
                {"transfers":[{"hbar":{"accountId":"0.0.2","amount":"-1"}},{"hbar":{"accountId":"0.0.2","amount":"1"}}]}
                """,
                "TokenCreate",
                """
                {"name":"Test","symbol":"T","treasuryAccountId":"0.0.2"}
                """,
                "TokenMint",
                """
                {"tokenId":"0.0.4","amount":"1"}
                """,
                "TopicCreate",
                "{}",
                "ContractCreate",
                """
                {"initcode":"6080604052","gas":"100000"}
                """,
                "FileCreate",
                """
                {"contents":"a"}
                """);
        for (var entry : transactions.entrySet()) {
            var response = request("""
                    "transactionType":"%s","transactionParams":%s
                    """.formatted(entry.getKey(), entry.getValue()));
            assertTrue(response.indicatesSuccess(), entry.getKey() + response);
            var result = (Map<?, ?>) response.getResult();
            assertEquals("41", result.get("total"));
            assertEquals("1", result.get("highVolumeMultiplier"));
            assertEquals(Map.of("multiplier", 2, "subtotal", "24"), result.get("networkFee"));
            assertEquals(Map.of("base", "5", "extras", List.of()), result.get("serviceFee"));
            var extras = (List<?>) ((Map<?, ?>) result.get("nodeFee")).get("extras");
            assertEquals("2", ((Map<?, ?>) extras.getFirst()).get("feePerUnit"));
        }
        assertEquals(transactions.size(), requests.size());
        for (var request : requests) {
            assertTrue(request.getUrl().endsWith("/network/fees?mode=INTRINSIC"));
            assertNotNull(request.getBody());
        }
    }

    @Test
    void estimatesEachChunkOnce() throws Exception {
        var file = request("""
                "mode":"STATE","highVolumeThrottle":10000,"transactionType":"FileAppend",
                "transactionParams":{"fileId":"0.0.7","contents":"abcdefghij","chunkSize":2,"maxChunks":5,
                "sessionId":"other","commonTransactionParams":{"signers":["%s"]}}
                """.formatted(key));
        assertTrue(file.indicatesSuccess(), file.toString());
        assertEquals("205", ((Map<?, ?>) file.getResult()).get("total"));
        assertEquals(5, requests.size());
        assertTrue(requests.getFirst().getUrl().endsWith("/network/fees?mode=STATE&high_volume_throttle=10000"));
        requests.clear();
        var topic = request("""
                "transactionType":"TopicMessageSubmit",
                "transactionParams":{"topicId":"0.0.8","message":"abcdefghijklmnop","chunkSize":2,"maxChunks":8}
                """);
        assertTrue(topic.indicatesSuccess(), topic.toString());
        assertEquals("328", ((Map<?, ?>) topic.getResult()).get("total"));
        assertEquals(8, requests.size());
    }

    @Test
    void rejectsInvalidInputBeforeMirrorCall() throws Exception {
        for (String invalid : List.of(
                "\"mode\":\"invalid\"",
                "\"transactionParams\":{}",
                "\"transactionType\":\"UnknownTx\"",
                "\"transactionType\":\"TransferCrypto\"",
                "\"highVolumeThrottle\":-1",
                "\"highVolumeThrottle\":4294967296")) {
            var error = request(invalid).getError();
            assertEquals(-32603, error.getCode(), invalid);
            assertNotNull(((Map<?, ?>) error.getData()).get("message"));
        }
        assertTrue(requests.isEmpty());
    }
}
