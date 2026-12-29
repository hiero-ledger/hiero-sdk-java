// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk.param;

import com.hedera.hashgraph.tck.methods.JSONRPC2Param;
import com.hedera.hashgraph.tck.util.JSONRPCParamParser;
import java.util.HashMap;
import java.util.Map;

public record FeeEstimateQueryParams(
        String mode,
        long highVolumeThrottle,
        String transactionType,
        Map<String, Object> transactionParams,
        String sessionId)
        implements JSONRPC2Param {
    @SuppressWarnings("unchecked")
    public static FeeEstimateQueryParams parse(Map<String, Object> params) {
        String session = JSONRPCParamParser.parseSessionId(params);
        var nested = new HashMap<>((Map<String, Object>) params.getOrDefault("transactionParams", Map.of()));
        nested.put("sessionId", session);
        return new FeeEstimateQueryParams(
                (String) params.getOrDefault("mode", "INTRINSIC"),
                (Long) params.getOrDefault("highVolumeThrottle", 0L),
                (String) params.get("transactionType"),
                nested,
                session);
    }
}
