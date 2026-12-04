// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hedera.hashgraph.sdk.Cancellation;
import com.hedera.hashgraph.sdk.HttpMethod;
import com.hedera.hashgraph.sdk.HttpRequest;
import com.hedera.hashgraph.sdk.HttpTransport;
import com.hedera.hashgraph.sdk.HttpTransportErrorKind;
import com.hedera.hashgraph.sdk.HttpTransportException;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.tck.methods.sdk.param.BaseParams;
import com.hedera.hashgraph.tck.methods.sdk.param.SetupParams;
import com.hedera.hashgraph.tck.methods.sdk.param.account.MirrorNodeAccountBalanceParams;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@code setup} parameter {@code mirrorNodeRestUrl}: routing, validation, and closing the transport
 * the server injects.
 */
class SdkServiceMirrorNodeRestUrlTest {
    private static final String SESSION_ID = "session-mirror-node-rest-url";
    private static final String BALANCES_REQUEST = "GET /api/v1/balances?account.id=0.0.1001";

    private final SdkService sdkService = new SdkService();
    private final AccountService accountService = new AccountService(sdkService);
    private final List<TestMirror> mirrors = new CopyOnWriteArrayList<>();

    /** A mirror REST stand-in that answers every request with a balance of 4200 tinybars. */
    private record TestMirror(HttpServer server, List<String> requests) {
        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1";
        }
    }

    private TestMirror startMirror() throws IOException {
        var requests = new CopyOnWriteArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            var body = ("{\"timestamp\":\"1700000000.000000000\",\"balances\":[{\"account\":\"0.0.1001\","
                            + "\"balance\":4200,\"tokens\":[]}],\"links\":{\"next\":null}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        var mirror = new TestMirror(server, requests);
        mirrors.add(mirror);
        return mirror;
    }

    private static SetupParams setupParams(Optional<String> mirrorNodeRestUrl, boolean localNetwork) {
        var key = PrivateKey.generateED25519().toString();
        return localNetwork
                ? new SetupParams(
                        "0.0.2",
                        key,
                        Optional.of("127.0.0.1:50211"),
                        Optional.of("0.0.3"),
                        Optional.of("127.0.0.1:5600"),
                        mirrorNodeRestUrl,
                        SESSION_ID)
                : new SetupParams(
                        "0.0.2",
                        key,
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        mirrorNodeRestUrl,
                        SESSION_ID);
    }

    private String getBalance() throws Exception {
        return accountService
                .getMirrorNodeAccountBalance(new MirrorNodeAccountBalanceParams("0.0.1001", SESSION_ID))
                .hbars();
    }

    private HttpTransport injectedTransport() {
        return sdkService.getClient(SESSION_ID).getMirrorNodeHttpConfig().getTransport();
    }

    private static void assertClosed(HttpTransport transport) {
        var request = HttpRequest.create(HttpMethod.GET, "http://127.0.0.1:9/api/v1/balances");
        var failure = assertThrows(
                CompletionException.class,
                () -> transport
                        .roundTrip(request, Cancellation.none())
                        .toCompletableFuture()
                        .join());
        var cause = assertInstanceOf(HttpTransportException.class, failure.getCause());
        assertEquals(HttpTransportErrorKind.CLIENT_CLOSED_ERROR, cause.getKind());
    }

    @BeforeEach
    void startDefaultMirror() throws IOException {
        startMirror();
    }

    @AfterEach
    void cleanUp() throws Exception {
        sdkService.reset(new BaseParams(SESSION_ID));
        mirrors.forEach(mirror -> mirror.server().stop(0));
    }

    @Test
    void sendsMirrorRestCallsToTheUrlOnTestnet() throws Exception {
        var mirror = mirrors.get(0);
        sdkService.setup(setupParams(Optional.of(mirror.baseUrl()), false));

        assertEquals("4200", getBalance());
        assertEquals(List.of(BALANCES_REQUEST), mirror.requests());
    }

    @Test
    void sendsMirrorRestCallsToTheUrlOnALocalNetwork() throws Exception {
        var mirror = mirrors.get(0);
        sdkService.setup(setupParams(Optional.of(mirror.baseUrl()), true));

        assertEquals("4200", getBalance());
        assertEquals(List.of(BALANCES_REQUEST), mirror.requests());
    }

    @Test
    void acceptsATrailingSlash() throws Exception {
        var mirror = mirrors.get(0);
        sdkService.setup(setupParams(Optional.of(mirror.baseUrl() + "/"), false));

        getBalance();

        assertEquals(List.of(BALANCES_REQUEST), mirror.requests());
    }

    @Test
    void rejectsAnInvalidUrlWithoutRegisteringAClient() {
        for (var value : List.of(
                "/api/v1",
                "http:///api/v1",
                "ftp://127.0.0.1/api/v1",
                "http://127.0.0.1:5551/api/v1?a=b",
                "http://127.0.0.1:5551/api/v1#top",
                "http://[::1")) {
            var failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> sdkService.setup(setupParams(Optional.of(value), false)),
                    value);
            assertTrue(failure.getMessage().startsWith("mirrorNodeRestUrl must"), failure.getMessage());
            assertThrows(NullPointerException.class, () -> sdkService.getClient(SESSION_ID), value);
        }
    }

    @Test
    void resetClosesTheInjectedTransport() throws Exception {
        sdkService.setup(setupParams(Optional.of(mirrors.get(0).baseUrl()), false));
        var transport = injectedTransport();

        sdkService.reset(new BaseParams(SESSION_ID));

        assertClosed(transport);
    }

    @Test
    void setupClosesTheTransportOfTheClientItReplaces() throws Exception {
        var first = mirrors.get(0);
        var second = startMirror();
        sdkService.setup(setupParams(Optional.of(first.baseUrl()), false));
        var replaced = injectedTransport();

        sdkService.setup(setupParams(Optional.of(second.baseUrl()), false));
        getBalance();

        assertEquals(List.of(), first.requests());
        assertEquals(List.of(BALANCES_REQUEST), second.requests());
        assertClosed(replaced);
    }
}
