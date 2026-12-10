// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk.param.clpr;

import com.hedera.hashgraph.tck.methods.JSONRPC2Param;
import com.hedera.hashgraph.tck.util.JSONRPCParamParser;
import java.util.Map;
import java.util.Optional;

/** CLPR Mirror lookup IDs are 32-byte hex strings without a prefix. */
@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public record ClprMirrorLookupParams(Optional<String> channelId, Optional<String> connectorId, String sessionId)
        implements JSONRPC2Param {
    public static ClprMirrorLookupParams parse(Map<String, Object> values) {
        return new ClprMirrorLookupParams(
                Optional.ofNullable((String) values.get("channelId")),
                Optional.ofNullable((String) values.get("connectorId")),
                JSONRPCParamParser.parseSessionId(values));
    }
}
