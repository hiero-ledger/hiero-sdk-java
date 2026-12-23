// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk.response;

import com.hedera.hashgraph.sdk.FeeEstimate;
import com.hedera.hashgraph.sdk.FeeEstimateResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public record FeeEstimateQueryResponse(
        String highVolumeMultiplier, Network networkFee, Component nodeFee, Component serviceFee, String total) {
    public record Network(int multiplier, String subtotal) {}

    public record Component(String base, List<Extra> extras) {}

    public record Extra(String name, long included, long count, long charged, String feePerUnit, String subtotal) {}

    public static FeeEstimateQueryResponse from(List<FeeEstimateResponse> estimates) {
        var first = estimates.getFirst();
        long subtotal = 0;
        long total = 0;
        for (var estimate : estimates) {
            subtotal = Math.addExact(subtotal, estimate.getNetwork().getSubtotal());
            total = Math.addExact(total, estimate.getTotal());
        }
        return new FeeEstimateQueryResponse(
                Long.toString(first.getHighVolumeMultiplier()),
                new Network(first.getNetwork().getMultiplier(), Long.toString(subtotal)),
                component(estimates, FeeEstimateResponse::getNode),
                component(estimates, FeeEstimateResponse::getService),
                Long.toString(total));
    }

    private static Component component(
            List<FeeEstimateResponse> estimates, Function<FeeEstimateResponse, FeeEstimate> get) {
        long base = 0;
        var extras = new ArrayList<Extra>();
        for (var estimate : estimates) {
            var fee = get.apply(estimate);
            base = Math.addExact(base, fee.getBase());
            for (var extra : fee.getExtras()) {
                extras.add(new Extra(
                        extra.getName(),
                        extra.getIncluded(),
                        extra.getCount(),
                        extra.getCharged(),
                        Long.toString(extra.getFeePerUnit()),
                        Long.toString(extra.getSubtotal())));
            }
        }
        return new Component(Long.toString(base), extras);
    }
}
