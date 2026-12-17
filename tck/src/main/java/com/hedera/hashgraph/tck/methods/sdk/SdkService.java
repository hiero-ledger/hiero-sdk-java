// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import com.hedera.hashgraph.sdk.AccountId;
import com.hedera.hashgraph.sdk.Client;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Method;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Service;
import com.hedera.hashgraph.tck.methods.AbstractJSONRPC2Service;
import com.hedera.hashgraph.tck.methods.sdk.param.BaseParams;
import com.hedera.hashgraph.tck.methods.sdk.param.PingParams;
import com.hedera.hashgraph.tck.methods.sdk.param.SetupParams;
import com.hedera.hashgraph.tck.methods.sdk.response.SetupResponse;
import com.hedera.hashgraph.tck.util.MirrorNodeRestUrlTransport;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

/**
 * SdkService for managing the {@link Client} setup and reset
 */
@JSONRPC2Service
public class SdkService extends AbstractJSONRPC2Service {
    // Leave room for recovery probes within the TCK's 90-second recovery window.
    private static final Duration PING_TIMEOUT = Duration.ofSeconds(30);

    private final ConcurrentMap<String, Client> clients = new ConcurrentHashMap<>();

    @JSONRPC2Method("setup")
    public SetupResponse setup(final SetupParams params) throws Exception {
        // Validate before any client or executor exists, so a rejected setup leaves nothing open.
        Optional<String> mirrorRestBaseUrl = params.mirrorNodeRestUrl().map(MirrorNodeRestUrlTransport::parseBaseUrl);

        var clientExecutor = Executors.newFixedThreadPool(16);
        String clientType;
        if (params.nodeIp().isPresent()
                && params.nodeAccountId().isPresent()
                && params.mirrorNetworkIp().isPresent()) {
            // Custom client setup
            Map<String, AccountId> node = new HashMap<>();
            var nodeId = AccountId.fromString(params.nodeAccountId().get());
            node.put(params.nodeIp().get(), nodeId);
            Client client = Client.forNetwork(node, clientExecutor);
            clientType = "custom";
            client.setMirrorNetwork(List.of(params.mirrorNetworkIp().get()));
            registerClient(params.sessionId(), client);
        } else {
            // Default to testnet
            Client client = Client.forTestnet(clientExecutor);
            clientType = "testnet";
            registerClient(params.sessionId(), client);
        }

        Client client = getClient(params.sessionId());
        client.setOperator(
                AccountId.fromString(params.operatorAccountId()), PrivateKey.fromString(params.operatorPrivateKey()));
        mirrorRestBaseUrl.ifPresent(baseUrl -> MirrorNodeRestUrlTransport.apply(client, baseUrl));
        return new SetupResponse("Successfully setup " + clientType + " client.");
    }

    @JSONRPC2Method("setOperator")
    public SetupResponse setOperator(final SetupParams params) throws Exception {
        Client client = getClient(params.sessionId());
        client.setOperator(
                AccountId.fromString(params.operatorAccountId()), PrivateKey.fromString(params.operatorPrivateKey()));
        return new SetupResponse("");
    }

    @JSONRPC2Method("reset")
    public SetupResponse reset(final BaseParams params) throws Exception {
        Client client = clients.remove(params.sessionId());
        if (client != null) {
            MirrorNodeRestUrlTransport.close(client);
            client.close();
        }
        return new SetupResponse("");
    }

    @JSONRPC2Method("ping")
    public SetupResponse ping(final PingParams params) throws Exception {
        getClient(params.sessionId()).ping(AccountId.fromString(params.nodeAccountId()), PING_TIMEOUT);
        return new SetupResponse("Successfully pinged node " + params.nodeAccountId() + ".");
    }

    @JSONRPC2Method("pingAll")
    public SetupResponse pingAll(final BaseParams params) throws Exception {
        getClient(params.sessionId()).pingAll(PING_TIMEOUT);
        return new SetupResponse("Successfully pinged all nodes.");
    }

    public Client getClient(final String sessionId) {
        return Objects.requireNonNull(clients.get(sessionId), "No client found for session: " + sessionId);
    }

    private void registerClient(String sessionId, Client client) throws TimeoutException {
        Client existing = clients.put(sessionId, client);
        if (existing != null) {
            MirrorNodeRestUrlTransport.close(existing);
            existing.close();
        }
    }
}
