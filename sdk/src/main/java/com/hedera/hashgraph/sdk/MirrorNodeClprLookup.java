// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.sdk;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Shared REST response handling for exact CLPR lookups. */
final class MirrorNodeClprLookup {
    private static final Pattern UINT64 = Pattern.compile("[0-9]+");
    private static final Pattern TIMESTAMP = Pattern.compile("([0-9]+)(?:\\.([0-9]{1,9}))?");
    private static final Pattern HEX_BYTES = Pattern.compile("0x(?:[A-Fa-f0-9]{2})*");

    private MirrorNodeClprLookup() {}

    static JsonObject fetch(Client client, String draftPath, String controllerPath, String collection, Status missing)
            throws PrecheckStatusException {
        var policy = client.getMirrorNodeHttpConfig().getRetryPolicy();
        if (policy.getRetryableStatusCodes().contains(400)) {
            policy = policy.withRetryableStatusCodes(policy.getRetryableStatusCodes().stream()
                    .filter(status -> status != 400)
                    .toList());
        }
        var http = client.newMirrorNodeHttpClient(policy);
        var total = MirrorNodeHttpClient.resolveTotalDeadline(policy, client.getRequestTimeout(), null);
        var deadline = MirrorNodeHttpClient.CallDeadline.startingNow(total);
        var response = http.get(MirrorNodeRestPath.of(draftPath), Cancellation.none(), deadline);
        // Current controllers use bare IDs and return a Connector deletion flag in the row.
        if (response.getStatusCode() == 400) {
            response = http.get(MirrorNodeRestPath.of(controllerPath), Cancellation.none(), deadline);
        }
        if (response.getStatusCode() != 200) {
            throw new IllegalStateException("Mirror Node error: HTTP " + response.getStatusCode() + ": "
                    + MirrorNodeErrorMessage.describe(response));
        }

        var json = JsonParser.parseString(new String(response.getBody(), StandardCharsets.UTF_8))
                .getAsJsonObject();
        var rows = json.get(collection);
        if (rows == null || !rows.isJsonArray()) {
            throw new IllegalStateException("Mirror Node response has no " + collection + " array");
        }
        var array = rows.getAsJsonArray();
        if (array.isEmpty()) {
            throw new PrecheckStatusException(missing, null);
        }
        if (array.size() != 1 || !array.get(0).isJsonObject()) {
            throw new IllegalStateException("Expected one Mirror Node " + collection + " row");
        }
        return array.get(0).getAsJsonObject();
    }

    static @Nullable String text(JsonObject row, String name) {
        var value = row.get(name);
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (!value.isJsonPrimitive()) {
            throw new IllegalStateException("Invalid Mirror Node CLPR field " + name);
        }
        return value.getAsString();
    }

    static String required(JsonObject row, String name) {
        var value = text(row, name);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Missing Mirror Node CLPR field " + name);
        }
        return value;
    }

    static @Nullable ByteString bytes(JsonObject row, String name) {
        var value = text(row, name);
        if (value == null) {
            return null;
        }
        if (!HEX_BYTES.matcher(value).matches()) {
            throw new IllegalStateException("Invalid Mirror Node CLPR hex field " + name);
        }
        return ByteString.copyFrom(HexFormat.of().parseHex(value.substring(2)));
    }

    static @Nullable ContractId contract(JsonObject row, String name) {
        var value = text(row, name);
        return value == null ? null : ContractId.fromString(value);
    }

    static long uint64(JsonObject row, String name) {
        var value = required(row, name);
        if (!UINT64.matcher(value).matches()) {
            throw new IllegalStateException("Invalid Mirror Node CLPR unsigned integer " + name);
        }
        return Long.parseUnsignedLong(value);
    }

    static Instant timestamp(JsonObject row, String name) {
        var value = required(row, name);
        var matcher = TIMESTAMP.matcher(value);
        if (!matcher.matches()) {
            throw new IllegalStateException("Invalid Mirror Node CLPR timestamp " + name);
        }
        var fraction = matcher.group(2);
        var nanos = fraction == null ? 0 : Integer.parseInt((fraction + "000000000").substring(0, 9));
        return Instant.ofEpochSecond(Long.parseLong(matcher.group(1)), nanos);
    }

    static Key adminKey(JsonObject key) {
        var value = required(key, "key");
        try {
            return switch (required(key, "_type").toUpperCase(Locale.ROOT)) {
                case "ED25519" -> PublicKey.fromStringED25519(value);
                case "ECDSA_SECP256K1" -> PublicKey.fromStringECDSA(value);
                case "PROTOBUFENCODED" ->
                    Objects.requireNonNull(Key.fromBytes(HexFormat.of().parseHex(value)));
                default -> throw new IllegalStateException("Unknown Mirror Node CLPR admin key type");
            };
        } catch (IllegalArgumentException | InvalidProtocolBufferException e) {
            throw new IllegalStateException("Invalid Mirror Node CLPR admin key", e);
        }
    }

    static ByteString requiredId(@Nullable ByteString id, String name) {
        if (id == null) {
            throw new IllegalStateException(name + " must be set before executing the Mirror Node lookup");
        }
        return id;
    }

    static String hexId(ByteString id) {
        return "0x" + HexFormat.of().formatHex(id.toByteArray());
    }
}
