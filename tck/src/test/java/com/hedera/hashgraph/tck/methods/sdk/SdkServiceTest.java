// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import com.hedera.hashgraph.sdk.AccountId;
import com.hedera.hashgraph.sdk.Client;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.tck.methods.sdk.param.*;
import com.hedera.hashgraph.tck.methods.sdk.response.*;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SdkServiceTest {

    private final SdkService sdkService = new SdkService();

    @Test
    void testPingMethodsBoundEachProbeAndPropagateFailures() throws Exception {
        var service = spy(new SdkService());
        var client = mock(Client.class);
        var nodeId = AccountId.fromString("0.0.3");
        var timeout = Duration.ofSeconds(30);
        doReturn(client).when(service).getClient("session-ping");

        assertEquals(
                "SUCCESS", service.ping(new PingParams("0.0.3", "session-ping")).status());
        assertEquals("SUCCESS", service.pingAll(new BaseParams("session-ping")).status());
        verify(client).ping(nodeId, timeout);
        verify(client).pingAll(timeout);

        doThrow(new TimeoutException("unreachable")).when(client).ping(nodeId, timeout);
        doThrow(new TimeoutException("unreachable")).when(client).pingAll(timeout);
        assertThrows(TimeoutException.class, () -> service.ping(new PingParams("0.0.3", "session-ping")));
        assertThrows(TimeoutException.class, () -> service.pingAll(new BaseParams("session-ping")));
    }

    @Test
    void testSetup() throws Exception {
        // Given
        var sessionId = "session-1";
        SetupParams params = new SetupParams(
                "0.0.2",
                "302e020100300506032b65700422042091132178e72057a1d7528025956fe39b0b847f200ab59b2fdd367017f3087137",
                Optional.of("127.0.0.1:35211"),
                Optional.of("0.0.3"),
                Optional.of("http://127.0.0.1:38081"),
                Optional.empty(),
                sessionId);

        // When
        SetupResponse response = sdkService.setup(params);

        // Then
        assertEquals("Successfully setup custom client.", response.message());

        response = sdkService.reset(new BaseParams(sessionId));

        assertEquals("", response.message());
        assertThrows(NullPointerException.class, () -> sdkService.getClient(sessionId));
    }

    @Test
    void testSetOperator() throws Exception {
        var initialKey = PrivateKey.generateED25519();
        var sessionId = "session-set-operator";
        SetupParams setupParams = new SetupParams(
                "0.0.2",
                initialKey.toString(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                sessionId);

        sdkService.setup(setupParams);

        var newOperatorKey = PrivateKey.generateED25519();
        var newOperatorAccountId = AccountId.fromString("0.0.3");
        SetupParams setOperatorParams = new SetupParams(
                newOperatorAccountId.toString(),
                newOperatorKey.toString(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                sessionId);

        SetupResponse response = sdkService.setOperator(setOperatorParams);

        assertEquals("SUCCESS", response.status());
        var client = sdkService.getClient(sessionId);
        assertEquals(newOperatorAccountId, client.getOperatorAccountId());
        assertEquals(newOperatorKey.getPublicKey(), client.getOperatorPublicKey());

        sdkService.reset(new BaseParams(sessionId));
    }

    @Test
    void testSetupFail() {
        // Given
        SetupParams params = new SetupParams(
                "operatorAccountId",
                "operatorPrivateKey",
                Optional.of("nodeIp"),
                Optional.of("3asdf"),
                Optional.of("127.0.0.1:35211"),
                Optional.empty(),
                "session-2");

        // then
        assertThrows(Exception.class, () -> sdkService.setup(params));
    }
}
