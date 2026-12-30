// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import static org.assertj.core.api.Assertions.assertThat;

import com.esaulpaugh.headlong.rlp.RLPEncoder;
import com.google.common.primitives.Bytes;
import java.util.List;
import org.bouncycastle.util.encoders.Hex;
import org.junit.jupiter.api.Test;

public class EthereumTransactionDataEip1559Test {
    private static final byte[] ACCESS_LIST_ADDRESS = Hex.decode("0102030405060708090a0b0c0d0e0f1011121314");
    private static final byte[] STORAGE_KEY =
            Hex.decode("0000000000000000000000000000000000000000000000000000000000000001");

    private static EthereumTransactionDataEip1559 createEip1559Data(byte[] accessList) {
        return new EthereumTransactionDataEip1559(
                Hex.decode("012a"),
                Hex.decode("02"),
                Hex.decode("2f"),
                Hex.decode("30"),
                Hex.decode("018000"),
                Hex.decode("7e3a9eaf9bcc39e2ffa38eb30bf7a93feacbc181"),
                Hex.decode("0de0b6b3a7640000"),
                Hex.decode("123456"),
                accessList,
                Hex.decode("01"),
                Hex.decode("df48f2efd10421811de2bfb125ab75b2d3c44139c4642837fb1fccce911fd479"),
                Hex.decode("1aaf7ae92bee896651dfc9d99ae422a296bf5d9f1ca49b2d96d82b79eb112d66"));
    }

    private static byte[] createAccessList() {
        return AccessListItem.encodeAccessList(
                List.of(new AccessListItem().setAddress(ACCESS_LIST_ADDRESS).addStorageKey(STORAGE_KEY)));
    }

    @Test
    public void eip1559ToFromBytesWithAccessList() {
        var data = createEip1559Data(createAccessList());

        var encodedHex = Hex.toHexString(data.toBytes());
        var decoded = (EthereumTransactionDataEip1559) EthereumTransactionData.fromBytes(Hex.decode(encodedHex));

        assertThat(encodedHex).isEqualTo(Hex.toHexString(decoded.toBytes()));
        assertThat(Hex.toHexString(decoded.chainId)).isEqualTo("012a");
        assertThat(Hex.toHexString(decoded.nonce)).isEqualTo("02");
        assertThat(Hex.toHexString(decoded.maxPriorityGas)).isEqualTo("2f");
        assertThat(Hex.toHexString(decoded.maxGas)).isEqualTo("30");
        assertThat(Hex.toHexString(decoded.gasLimit)).isEqualTo("018000");
        assertThat(Hex.toHexString(decoded.to)).isEqualTo("7e3a9eaf9bcc39e2ffa38eb30bf7a93feacbc181");
        assertThat(Hex.toHexString(decoded.value)).isEqualTo("0de0b6b3a7640000");
        assertThat(Hex.toHexString(decoded.callData)).isEqualTo("123456");
        assertThat(decoded.accessList).containsExactly(data.accessList);

        var decodedItems = decoded.getAccessListItems();
        assertThat(decodedItems).hasSize(1);
        assertThat(decodedItems.getFirst().getAddress()).containsExactly(ACCESS_LIST_ADDRESS);
        assertThat(decodedItems.getFirst().getStorageKeys()).hasSize(1);
        assertThat(decodedItems.getFirst().getStorageKeys().getFirst()).containsExactly(STORAGE_KEY);

        assertThat(Hex.toHexString(decoded.recoveryId)).isEqualTo("01");
        assertThat(Hex.toHexString(decoded.r))
                .isEqualTo("df48f2efd10421811de2bfb125ab75b2d3c44139c4642837fb1fccce911fd479");
        assertThat(Hex.toHexString(decoded.s))
                .isEqualTo("1aaf7ae92bee896651dfc9d99ae422a296bf5d9f1ca49b2d96d82b79eb112d66");
    }

    @Test
    void manualEncodingMatchesHeadlongSequence() {
        var data = createEip1559Data(createAccessList());

        var manualPayload = RLPEncoder.list(
                data.chainId,
                data.nonce,
                data.maxPriorityGas,
                data.maxGas,
                data.gasLimit,
                data.to,
                data.value,
                data.callData,
                List.of(List.of(ACCESS_LIST_ADDRESS, List.of(STORAGE_KEY))),
                data.recoveryId,
                data.r,
                data.s);

        var manualBytes = Bytes.concat(new byte[] {0x02}, manualPayload);

        assertThat(data.toBytes()).containsExactly(manualBytes);
        assertThat(EthereumTransactionDataEip1559.fromBytes(manualBytes).toBytes())
                .containsExactly(manualBytes);
    }

    @Test
    void unsignedPayloadEncodesAccessListAsRlpList() {
        var data = createEip1559Data(createAccessList());

        var manualPayload = RLPEncoder.list(
                data.chainId,
                data.nonce,
                data.maxPriorityGas,
                data.maxGas,
                data.gasLimit,
                data.to,
                data.value,
                data.callData,
                List.of(List.of(ACCESS_LIST_ADDRESS, List.of(STORAGE_KEY))));

        assertThat(data.toUnsignedRlp()).containsExactly(manualPayload);
    }

    @Test
    void unsignedPayloadEncodesEmptyAccessListAsRlpList() {
        var data = createEip1559Data(new byte[0]);

        var manualPayload = RLPEncoder.list(
                data.chainId,
                data.nonce,
                data.maxPriorityGas,
                data.maxGas,
                data.gasLimit,
                data.to,
                data.value,
                data.callData,
                List.of());

        assertThat(data.toUnsignedRlp()).containsExactly(manualPayload);
    }
}
