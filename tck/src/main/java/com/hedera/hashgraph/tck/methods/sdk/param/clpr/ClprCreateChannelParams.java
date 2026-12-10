// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk.param.clpr;

import com.hedera.hashgraph.tck.methods.JSONRPC2Param;
import com.hedera.hashgraph.tck.methods.sdk.param.CommonTransactionParams;
import com.hedera.hashgraph.tck.util.JSONRPCParamParser;
import java.util.Map;
import java.util.Optional;

/**
 * Parameters for {@code createClprChannel}.
 * Hex byte strings have no {@code 0x} prefix.
 */
@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public record ClprCreateChannelParams(
        Optional<String> channelId,
        Optional<String> salt,
        Optional<String> peerVerifier,
        Optional<String> verifierContract,
        Optional<String> configProofBytes,
        Optional<String> endpointManifestProofBytes,
        Optional<CommonTransactionParams> commonTransactionParams,
        String sessionId)
        implements JSONRPC2Param {
    public static ClprCreateChannelParams parse(Map<String, Object> jrpcParams) throws Exception {
        return new ClprCreateChannelParams(
                Optional.ofNullable((String) jrpcParams.get("channelId")),
                Optional.ofNullable((String) jrpcParams.get("salt")),
                Optional.ofNullable((String) jrpcParams.get("peerVerifier")),
                Optional.ofNullable((String) jrpcParams.get("verifierContract")),
                Optional.ofNullable((String) jrpcParams.get("configProofBytes")),
                Optional.ofNullable((String) jrpcParams.get("endpointManifestProofBytes")),
                JSONRPCParamParser.parseCommonTransactionParams(jrpcParams),
                JSONRPCParamParser.parseSessionId(jrpcParams));
    }
}
