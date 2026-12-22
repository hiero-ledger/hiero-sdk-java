// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import java.util.Objects;

/**
 * Byte and key encoding helpers for CLPR.
 */
final class ClprOwnership {
    private ClprOwnership() {}

    /**
     * Validates that a field is exactly 32 bytes and returns a copy.
     */
    static byte[] requireBytes32(byte[] value, String fieldName) {
        if (value == null || value.length != 32) {
            throw new IllegalArgumentException(fieldName + " must be exactly 32 bytes");
        }
        return value.clone();
    }

    static byte[] decodeBytes32(com.google.protobuf.ByteString value, String fieldName) {
        if (value.size() != 32) {
            throw new IllegalArgumentException(fieldName + " must be exactly 32 bytes");
        }
        return value.toByteArray();
    }

    /**
     * Canonical ownership key encoding: 64-byte uncompressed {@code x || y} for ECDSA secp256k1,
     * or the raw 32 bytes for Ed25519.
     */
    static byte[] encodePublicKey(PublicKey publicKey) {
        Objects.requireNonNull(publicKey, "ownership key must not be null");
        return publicKey.isECDSA() ? publicKey.toBytesRawUncompressed() : publicKey.toBytesRaw();
    }

    static byte[] hash(byte[]... parts) {
        int length = 0;
        for (var part : parts) {
            length += part.length;
        }
        var preimage = new byte[length];
        int offset = 0;
        for (var part : parts) {
            System.arraycopy(part, 0, preimage, offset, part.length);
            offset += part.length;
        }
        return Crypto.calcKeccak256(preimage);
    }
}
