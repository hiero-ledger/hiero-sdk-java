// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import static com.hedera.hashgraph.sdk.ClprTestSupport.bytes32;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class MirrorNodeClprQueryTest {
    private static final String CHANNEL = "0x" + "01".repeat(32);
    private static final String CONNECTOR = "0x" + "02".repeat(32);
    private static final String CHANNEL_PATH = "/api/v1/clpr/channels?channel.id=";
    private static final String CONNECTOR_PATH = "/api/v1/clpr/channels/" + CHANNEL + "/connectors?connector.id=";
    private static final String ADMIN_KEY =
            "2a28080112240a221220d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a";

    @Test
    void usesBareChannelIdAndReadsControllerResponse() throws Exception {
        var body = """
                {"channels":[{
                  "channel_id":"%s","chain_id":"eip155:1","status":"ACTIVE",
                  "verifier_contract_id":null,"verifier_fingerprint":null,"trust_anchor_id":null,
                  "next_message_id":18446744073709551615,"acked_message_id":"9007199254740993",
                  "received_message_id":0,"created_timestamp":"1726874200.000000001",
                  "timestamp":{"from":"1726874345.123456789","to":null}
                }],"links":{"next":null}}
                """.formatted(CHANNEL);
        var targets = new ArrayList<String>();
        try (var client = client(targets, response(200, body))) {
            var row = new MirrorNodeClprChannelQuery().setChannelId(bytes32(1)).execute(client);
            assertThat(row.verifierContractId()).isNull();
            assertThat(row.verifierFingerprint()).isNull();
            assertThat(Long.toUnsignedString(row.nextMessageId())).isEqualTo("18446744073709551615");
            assertThat(row.ackedMessageId()).isEqualTo(9007199254740993L);
            assertThat(row.createdTimestamp()).isEqualTo(Instant.ofEpochSecond(1726874200L, 1));
            assertThat(row.modifiedTimestamp()).isEqualTo(Instant.ofEpochSecond(1726874345L, 123456789));
        }
        assertThat(targets).containsExactly(CHANNEL_PATH + CHANNEL);
    }

    @Test
    void mapsUnrecognizedChannelStatusToUnknown() throws Exception {
        var body = """
                {"channels":[{
                  "channel_id":"%s","chain_id":"eip155:1","status":"PENDING",
                  "next_message_id":0,"acked_message_id":0,"received_message_id":0,
                  "created_timestamp":"1726874200.000000001","timestamp":{"from":"1726874345.123456789"}
                }]}
                """.formatted(CHANNEL);
        try (var client = client(new ArrayList<>(), response(200, body))) {
            var row = new MirrorNodeClprChannelQuery().setChannelId(bytes32(1)).execute(client);
            assertThat(row.status()).isEqualTo(MirrorNodeClprChannel.ChannelStatus.UNKNOWN);
        }
    }

    @Test
    void rejectsMalformedProtobufAdminKeyHex() throws Exception {
        var json = connector(false).replace(ADMIN_KEY, ADMIN_KEY.substring(1));
        try (var client = client(new ArrayList<>(), response(200, json))) {
            assertThatThrownBy(() -> connectorQuery().execute(client))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid Mirror Node CLPR admin key");
        }
    }

    @Test
    void usesBareConnectorIdAndDecodesAdminKeyAndStake() throws Exception {
        var targets = new ArrayList<String>();
        try (var client = client(targets, response(200, connector(false)))) {
            var row = connectorQuery().execute(client);
            assertThat(row.adminKey()).isInstanceOf(KeyList.class);
            ((KeyList) row.adminKey()).clear();
            assertThat(java.util.HexFormat.of().formatHex(row.adminKey().toBytes()))
                    .isEqualTo(ADMIN_KEY);
            assertThat(row.lockedStake().toTinybars()).isEqualTo(Long.MAX_VALUE);
            assertThat(row.inFlightMessageCount()).isEqualTo(-1L);
            assertThat(row.connectorContractId()).isNull();
        }
        assertThat(targets).containsExactly(CONNECTOR_PATH + CONNECTOR);
    }

    @Test
    void preservesSimpleAdminKeyProtobufEncoding() throws Exception {
        var key = ClprTestSupport.TEST_PRIVATE_KEY.getPublicKey();
        var wire = key.toProtobufKey().toByteArray();
        var json = connector(false).replace(ADMIN_KEY, java.util.HexFormat.of().formatHex(wire));
        try (var client = client(new ArrayList<>(), response(200, json))) {
            var row = connectorQuery().execute(client);
            assertThat(row.adminKey()).isEqualTo(key);
            assertThat(row.adminKeyBytes()).isEqualTo(wire);
        }
    }

    @Test
    void deletedConnectorAndIngestionLagSurfaceAsNotFound() throws Exception {
        try (var client = client(new ArrayList<>(), response(200, connector(true)))) {
            assertThatThrownBy(() -> connectorQuery().execute(client))
                    .isInstanceOfSatisfying(
                            PrecheckStatusException.class,
                            e -> assertThat(e.status).isEqualTo(Status.CLPR_CONNECTOR_NOT_FOUND));
        }
        try (var client = client(new ArrayList<>(), response(200, "{\"channels\":[]}"))) {
            assertThatThrownBy(() -> new MirrorNodeClprChannelQuery()
                            .setChannelId(bytes32(1))
                            .execute(client))
                    .isInstanceOfSatisfying(
                            PrecheckStatusException.class,
                            e -> assertThat(e.status).isEqualTo(Status.CLPR_CHANNEL_NOT_FOUND));
        }
    }

    @Test
    void surfacesHttpErrorsWithoutRetryingWithDifferentFilters() throws Exception {
        for (int status : List.of(400, 404)) {
            var targets = new ArrayList<String>();
            try (var client = client(targets, response(status, "{}"))) {
                assertThatThrownBy(() -> connectorQuery().execute(client)).hasMessageContaining("HTTP " + status);
            }
            assertThat(targets).containsExactly(CONNECTOR_PATH + CONNECTOR);
        }
    }

    private static MirrorNodeClprConnectorQuery connectorQuery() {
        return new MirrorNodeClprConnectorQuery().setChannelId(bytes32(1)).setConnectorId(bytes32(2));
    }

    private static String connector(boolean deleted) {
        return """
                {"connectors":[{
                  "channel_id":"%s","connector_id":"%s","deleted":%s,"connector_contract_id":null,
                  "admin_key":{"_type":"ProtobufEncoded","key":"%s"},"locked_stake":"9223372036854775807",
                  "in_flight_message_count":18446744073709551615,"slash_count":0,
                  "created_timestamp":"1726874345.123456789"
                }],"links":{"next":null}}
                """.formatted(CHANNEL, CONNECTOR, deleted, ADMIN_KEY);
    }

    private static HttpResponse response(int status, String body) {
        return HttpResponse.create(status, body.getBytes(StandardCharsets.UTF_8), Map.of());
    }

    private static Client client(List<String> targets, HttpResponse... responses) throws Exception {
        var queue = new java.util.ArrayDeque<>(List.of(responses));
        var transport = mock(HttpTransport.class);
        when(transport.roundTrip(any(), any())).thenAnswer(invocation -> {
            HttpRequest request = invocation.getArgument(0);
            var uri = URI.create(request.getUrl());
            targets.add(uri.getRawPath() + "?" + uri.getRawQuery());
            return CompletableFuture.completedFuture(queue.remove());
        });
        var client = Client.forNetwork(Map.of("127.0.0.1:1", new AccountId(0, 0, 3)));
        client.setMirrorNetwork(List.of("127.0.0.1:1"));
        return client.setMirrorNodeHttpConfig(client.getMirrorNodeHttpConfig().withTransport(transport));
    }
}
