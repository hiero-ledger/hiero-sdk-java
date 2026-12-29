// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import com.hedera.hashgraph.sdk.FeeEstimateMode;
import com.hedera.hashgraph.sdk.FeeEstimateQuery;
import com.hedera.hashgraph.sdk.FeeEstimateResponse;
import com.hedera.hashgraph.sdk.Transaction;
import com.hedera.hashgraph.sdk.proto.TransactionList;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Method;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Service;
import com.hedera.hashgraph.tck.methods.AbstractJSONRPC2Service;
import com.hedera.hashgraph.tck.methods.sdk.param.FeeEstimateQueryParams;
import com.hedera.hashgraph.tck.methods.sdk.param.contract.CreateContractParams;
import com.hedera.hashgraph.tck.methods.sdk.response.FeeEstimateQueryResponse;
import com.hedera.hashgraph.tck.util.JSONRPCParamParser;
import com.hedera.hashgraph.tck.util.TransactionBuilders;
import com.thetransactioncompany.jsonrpc2.JSONRPC2Error;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@JSONRPC2Service
public class FeeEstimateService extends AbstractJSONRPC2Service {
    private final SdkService sdkService;

    public FeeEstimateService(SdkService sdkService) {
        this.sdkService = sdkService;
    }

    @JSONRPC2Method("executeFeeEstimateQuery")
    public FeeEstimateQueryResponse executeFeeEstimateQuery(FeeEstimateQueryParams params) throws Exception {
        var mode = switch (params.mode()) {
            case "STATE" -> FeeEstimateMode.STATE;
            case "INTRINSIC" -> FeeEstimateMode.INTRINSIC;
            default -> throw error("Invalid mode, must be STATE or INTRINSIC");
        };
        if (params.highVolumeThrottle() < 0 || params.highVolumeThrottle() > 10000) {
            throw error("highVolumeThrottle must be between 0 and 10000");
        }
        var client = sdkService.getClient(params.sessionId());
        var transaction = buildTransaction(params);
        // Only one node copy of each chunk should contribute to the estimate.
        transaction.setNodeAccountIds(
                List.of(client.getNetwork().values().iterator().next()));
        JSONRPCParamParser.parseCommonTransactionParams(params.transactionParams())
                .ifPresent(common -> common.fillOutTransaction(transaction, client));
        transaction.freezeWith(client);

        // FeeEstimateQuery accepts one HAPI transaction per request.
        var chunks = TransactionList.parseFrom(transaction.toBytes()).getTransactionListList();
        var estimates = new ArrayList<FeeEstimateResponse>(chunks.size());
        var query = new FeeEstimateQuery().setMode(mode).setHighVolumeThrottle((int) params.highVolumeThrottle());
        for (var chunk : chunks) {
            try {
                estimates.add(query.setTransaction(chunk).execute(client));
            } catch (RuntimeException e) {
                // A newly started mirror can still be loading the genesis fee schedule.
                if (e.getMessage() != null && e.getMessage().contains("Unknown transaction type")) {
                    throw error("Unknown transaction type");
                }
                throw e;
            }
        }
        return FeeEstimateQueryResponse.from(estimates);
    }

    private static Transaction<?> buildTransaction(FeeEstimateQueryParams params) throws Exception {
        var nested = params.transactionParams();
        if (params.transactionType() == null || params.transactionType().isBlank()) {
            throw error("transactionType is required");
        }
        return switch (params.transactionType()) {
            case "AccountCreate" -> TransactionBuilders.AccountBuilder.buildCreate(nested);
            case "TransferCrypto" -> {
                if (!(nested.get("transfers") instanceof List<?> transfers) || transfers.isEmpty()) {
                    throw error("transfers is required");
                }
                yield TransactionBuilders.TransferBuilder.buildTransfer(nested);
            }
            case "TokenCreate" -> TransactionBuilders.TokenBuilder.buildCreate(nested);
            case "TokenMint" -> TransactionBuilders.TokenBuilder.buildMint(nested);
            case "TopicCreate" -> TransactionBuilders.TopicBuilder.buildCreate(nested);
            case "TopicMessageSubmit" -> TransactionBuilders.TopicBuilder.buildSubmitMessage(nested);
            case "ContractCreate" -> ContractService.buildCreateContract(CreateContractParams.parse(nested));
            case "FileCreate" -> TransactionBuilders.FileBuilder.buildCreate(nested);
            case "FileAppend" -> TransactionBuilders.FileBuilder.buildAppend(nested);
            default -> throw error("Unsupported transactionType");
        };
    }

    private static JSONRPC2Error error(String message) {
        return JSONRPC2Error.INTERNAL_ERROR.setData(Map.of("message", message));
    }
}
