// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk.examples;

import com.hedera.hashgraph.sdk.AccountId;
import com.hedera.hashgraph.sdk.ContractCallQuery;
import com.hedera.hashgraph.sdk.ContractExecuteTransaction;
import com.hedera.hashgraph.sdk.ContractFunctionParameters;
import com.hedera.hashgraph.sdk.ContractId;
import com.hedera.hashgraph.sdk.PrivateKey;
import io.github.cdimascio.dotenv.Dotenv;
import java.util.Objects;
import org.bouncycastle.util.encoders.Hex;

/**
 * Read the queue or explicitly send one message through the registered ClprSystemContract wrapper.
 * Both calls attach zero value. The operator covers network and gas costs.
 */
class ClprMessageExample {
    public static void main(String[] args) throws Exception {
        var env = Dotenv.configure().ignoreIfMissing().load();
        var wrapper = ContractId.fromString(required(env, "CLPR_CONNECTOR_CONTRACT_ID"));
        var channel = id(env, "CLPR_CHANNEL_ID");
        long gas = Long.parseLong(required(env, "CLPR_GAS"));
        if (gas <= 0) {
            throw new IllegalArgumentException("CLPR_GAS must be positive");
        }
        try (var client = ClientHelper.forName(required(env, "HEDERA_NETWORK"))) {
            client.setOperator(
                    AccountId.fromString(required(env, "OPERATOR_ID")),
                    PrivateKey.fromString(required(env, "OPERATOR_KEY")));
            switch (env.get("CLPR_ACTION", "queue")) {
                case "queue" -> {
                    var result = new ContractCallQuery()
                            .setContractId(wrapper)
                            .setGas(gas)
                            .setFunction("getChannelQueueState", new ContractFunctionParameters().addBytes32(channel))
                            .execute(client);
                    if (result.asBytes().length != 64) {
                        throw new IllegalStateException("Expected two queue counters from ClprSystemContract");
                    }
                    System.out.println("Received " + Long.toUnsignedString(result.getUint64(0)));
                    System.out.println("Acknowledged " + Long.toUnsignedString(result.getUint64(1)));
                }
                case "send" -> {
                    var result = new ContractExecuteTransaction()
                            .setContractId(wrapper)
                            .setGas(gas)
                            .setFunction(
                                    "sendMessage",
                                    new ContractFunctionParameters()
                                            .addBytes32(channel)
                                            .addBytes32(id(env, "CLPR_CONNECTOR_ID"))
                                            .addBytes(Hex.decode(required(env, "CLPR_TARGET_APPLICATION")))
                                            .addBytes(Hex.decode(required(env, "CLPR_MESSAGE_DATA"))))
                            .execute(client);
                    System.out.println("Enqueue transaction " + result.transactionId);
                    System.out.println("Enqueue status " + result.getReceipt(client).status);
                }
                default -> throw new IllegalArgumentException("CLPR_ACTION must be queue or send");
            }
        }
    }

    private static byte[] id(Dotenv env, String name) {
        var bytes = Hex.decode(required(env, name));
        if (bytes.length != 32) {
            throw new IllegalArgumentException(name + " must be exactly 32 bytes");
        }
        return bytes;
    }

    private static String required(Dotenv env, String name) {
        return Objects.requireNonNull(env.get(name), "Set " + name);
    }
}
