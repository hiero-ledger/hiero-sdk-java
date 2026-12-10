// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.methods.sdk;

import com.hedera.hashgraph.sdk.AccountId;
import com.hedera.hashgraph.sdk.ClprCreateChannelTransaction;
import com.hedera.hashgraph.sdk.ClprCreateConnectorTransaction;
import com.hedera.hashgraph.sdk.ClprDeleteChannelTransaction;
import com.hedera.hashgraph.sdk.ClprDeleteConnectorTransaction;
import com.hedera.hashgraph.sdk.ClprGetEndpointManifestQuery;
import com.hedera.hashgraph.sdk.ClprGetLedgerConfigurationQuery;
import com.hedera.hashgraph.sdk.ClprSubmitBundleTransaction;
import com.hedera.hashgraph.sdk.ClprThrottles;
import com.hedera.hashgraph.sdk.ClprUpdateLedgerConfigurationTransaction;
import com.hedera.hashgraph.sdk.ContractId;
import com.hedera.hashgraph.sdk.Hbar;
import com.hedera.hashgraph.sdk.Key;
import com.hedera.hashgraph.sdk.MirrorNodeClprChannelQuery;
import com.hedera.hashgraph.sdk.MirrorNodeClprConnectorQuery;
import com.hedera.hashgraph.sdk.PrivateKey;
import com.hedera.hashgraph.sdk.PublicKey;
import com.hedera.hashgraph.sdk.Query;
import com.hedera.hashgraph.sdk.Transaction;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Method;
import com.hedera.hashgraph.tck.annotation.JSONRPC2Service;
import com.hedera.hashgraph.tck.exception.InvalidJSONRPC2RequestException;
import com.hedera.hashgraph.tck.methods.AbstractJSONRPC2Service;
import com.hedera.hashgraph.tck.methods.sdk.param.CommonTransactionParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprCreateChannelParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprCreateConnectorParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprDeleteChannelParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprDeleteConnectorParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprMirrorLookupParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprQueryParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprSubmitBundleParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprThrottlesParams;
import com.hedera.hashgraph.tck.methods.sdk.param.clpr.ClprUpdateLedgerConfigurationParams;
import com.hedera.hashgraph.tck.methods.sdk.response.clpr.ClprEndpointManifestResponse;
import com.hedera.hashgraph.tck.methods.sdk.response.clpr.ClprLedgerConfigurationResponse;
import com.hedera.hashgraph.tck.methods.sdk.response.clpr.ClprTransactionResponse;
import com.hedera.hashgraph.tck.util.KeyUtils;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.bouncycastle.util.encoders.Hex;

/**
 * HIP-1535 CLPR methods. Method names are provisional until the TCK specification settles them.
 * Hex byte strings have no {@code 0x} prefix, and uint64 values are unsigned decimal strings.
 */
@JSONRPC2Service
public class ClprService extends AbstractJSONRPC2Service {
    private static final Duration DEFAULT_GRPC_DEADLINE = Duration.ofSeconds(10L);
    private static final Pattern HEX = Pattern.compile("^([0-9a-fA-F]{2})*$");
    private static final Pattern UINT = Pattern.compile("^\\d+$");

    private final SdkService sdkService;

    public ClprService(SdkService sdkService) {
        this.sdkService = sdkService;
    }

    @JSONRPC2Method("createClprChannel")
    public ClprTransactionResponse createClprChannel(final ClprCreateChannelParams params) throws Exception {
        var tx = new ClprCreateChannelTransaction();
        if (params.channelId().isPresent()) {
            tx.setChannelId(decode(params.channelId().get()));
        }
        if (params.verifierContract().isPresent()) {
            tx.setVerifierContract(
                    ContractId.fromString(params.verifierContract().get()));
        }
        if (params.configProofBytes().isPresent()) {
            tx.setConfigProofBytes(decode(params.configProofBytes().get()));
        }
        if (params.endpointManifestProofBytes().isPresent()) {
            tx.setEndpointManifestProofBytes(
                    decode(params.endpointManifestProofBytes().get()));
        }
        if (params.salt().isPresent()) {
            tx.setSalt(decode(params.salt().get()));
        }
        if (params.peerVerifier().isPresent()) {
            tx.setPeerVerifier(decode(params.peerVerifier().get()));
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("deleteClprChannel")
    public ClprTransactionResponse deleteClprChannel(final ClprDeleteChannelParams params) throws Exception {
        var tx = new ClprDeleteChannelTransaction();
        if (params.channelId().isPresent()) {
            tx.setChannelId(decode(params.channelId().get()));
        }
        if (params.ownershipCommitment().isPresent()) {
            tx.setOwnershipCommitment(decode(params.ownershipCommitment().get()));
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("submitClprBundle")
    public ClprTransactionResponse submitClprBundle(final ClprSubmitBundleParams params) throws Exception {
        var tx = new ClprSubmitBundleTransaction();
        if (params.channelId().isPresent()) {
            tx.setChannelId(decode(params.channelId().get()));
        }
        if (params.bundlePayload().isPresent()) {
            tx.setBundlePayload(decode(params.bundlePayload().get()));
        }
        if (params.expectedCachedManifestVersion().isPresent()) {
            tx.setExpectedCachedManifestVersion(
                    uint64(params.expectedCachedManifestVersion().get(), "expectedCachedManifestVersion"));
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("createClprConnector")
    public ClprTransactionResponse createClprConnector(final ClprCreateConnectorParams params) throws Exception {
        var tx = new ClprCreateConnectorTransaction();
        if (params.channelId().isPresent()) {
            tx.setChannelId(decode(params.channelId().get()));
        }
        if (params.connectorId().isPresent()) {
            tx.setConnectorId(decode(params.connectorId().get()));
        }
        if (params.salt().isPresent()) {
            tx.setSalt(decode(params.salt().get()));
        }
        if (params.connectorContract().isPresent()) {
            tx.setConnectorContract(
                    ContractId.fromString(params.connectorContract().get()));
        }
        if (params.adminKey().isPresent()) {
            var key = parseKey(params.adminKey().get());
            if (key == null) {
                throw new InvalidJSONRPC2RequestException("adminKey must be an SDK key string");
            }
            tx.setAdminKey(key instanceof PrivateKey privateKey ? privateKey.getPublicKey() : key);
        }
        if (params.lockedStake().isPresent()) {
            tx.setLockedStakeTinybars(uint64(params.lockedStake().get(), "lockedStake"));
        }
        if (params.identityKey().isPresent()) {
            if (!(parseKey(params.identityKey().get()) instanceof PublicKey identityKey)) {
                throw new InvalidJSONRPC2RequestException("identityKey must be a public key string");
            }
            tx.setIdentityKey(identityKey);
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("deleteClprConnector")
    public ClprTransactionResponse deleteClprConnector(final ClprDeleteConnectorParams params) throws Exception {
        var tx = new ClprDeleteConnectorTransaction();
        if (params.channelId().isPresent()) {
            tx.setChannelId(decode(params.channelId().get()));
        }
        if (params.connectorId().isPresent()) {
            tx.setConnectorId(decode(params.connectorId().get()));
        }
        if (params.stakeRecipient().isPresent()) {
            tx.setStakeRecipient(AccountId.fromString(params.stakeRecipient().get()));
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("updateClprLedgerConfiguration")
    public ClprTransactionResponse updateClprLedgerConfiguration(final ClprUpdateLedgerConfigurationParams params)
            throws Exception {
        var tx = new ClprUpdateLedgerConfigurationTransaction();
        if (params.throttles().isPresent()) {
            var limits = params.throttles().get();
            tx.setThrottles(ClprThrottles.of(
                    limits.maxMessagesPerBundle(),
                    limits.maxMessagePayloadBytes(),
                    uint64(limits.maxGasPerMessage(), "maxGasPerMessage"),
                    limits.maxQueueDepth(),
                    uint64(limits.maxSyncBytes(), "maxSyncBytes"),
                    limits.maxLocalEndpoints(),
                    limits.maxPeerEndpoints()));
        }
        return new ClprTransactionResponse(execute(tx, params.commonTransactionParams(), params.sessionId()));
    }

    @JSONRPC2Method("getClprLedgerConfiguration")
    public ClprLedgerConfigurationResponse getClprLedgerConfiguration(final ClprQueryParams params) throws Exception {
        var query = new ClprGetLedgerConfigurationQuery().setGrpcDeadline(DEFAULT_GRPC_DEADLINE);
        applyQueryPayment(query, params);
        var info = query.execute(sdkService.getClient(params.sessionId()));
        var limits = info.getThrottles();
        var timestamp = info.getTimestamp();
        return new ClprLedgerConfigurationResponse(
                Integer.toUnsignedLong(info.getProtocolVersion()),
                info.getChainId(),
                encode(info.getServiceAddress()),
                timestamp(timestamp),
                new ClprThrottlesParams(
                        limits.getMaxMessagesPerBundle(),
                        limits.getMaxMessagePayloadBytes(),
                        Long.toUnsignedString(limits.getMaxGasPerMessage()),
                        limits.getMaxQueueDepth(),
                        Long.toUnsignedString(limits.getMaxSyncBytes()),
                        limits.getMaxLocalEndpoints(),
                        limits.getMaxPeerEndpoints()),
                encode(info.getInitialTrustAnchor()),
                encode(info.getInitialTrustAnchorId()),
                encode(info.getConfigurationStateProof()));
    }

    @JSONRPC2Method("getClprEndpointManifest")
    public ClprEndpointManifestResponse getClprEndpointManifest(final ClprQueryParams params) throws Exception {
        var query = new ClprGetEndpointManifestQuery()
                .setForManifestRecovery(params.forManifestRecovery())
                .setGrpcDeadline(DEFAULT_GRPC_DEADLINE);
        applyQueryPayment(query, params);
        var info = query.execute(sdkService.getClient(params.sessionId()));
        return new ClprEndpointManifestResponse(
                Long.toUnsignedString(info.getVersion()),
                encode(info.getServiceAddress()),
                info.getEndpoints().stream()
                        .map(endpoint -> new ClprEndpointManifestResponse.Endpoint(
                                new ClprEndpointManifestResponse.ServiceEndpoint(
                                        endpoint.getServiceEndpoint().getIpAddress(),
                                        endpoint.getServiceEndpoint().getPort()),
                                encode(endpoint.getTlsCertificate()),
                                encode(endpoint.getAccountId())))
                        .toList(),
                encode(info.getManifestStateProof()));
    }

    @JSONRPC2Method("getMirrorNodeClprChannel")
    public ClprMirrorChannelResponse getMirrorNodeClprChannel(ClprMirrorLookupParams params) throws Exception {
        var query = new MirrorNodeClprChannelQuery()
                .setChannelId(HexFormat.of().parseHex(params.channelId().orElseThrow()));
        var row = query.execute(sdkService.getClient(params.sessionId()));
        return new ClprMirrorChannelResponse(
                encode(row.channelId().toByteArray()),
                row.chainId(),
                row.status().name(),
                row.verifierContractId() == null
                        ? null
                        : row.verifierContractId().toString(),
                row.verifierFingerprint() == null
                        ? null
                        : encode(row.verifierFingerprint().toByteArray()),
                row.trustAnchorId() == null ? null : encode(row.trustAnchorId().toByteArray()),
                Long.toUnsignedString(row.nextMessageId()),
                Long.toUnsignedString(row.ackedMessageId()),
                Long.toUnsignedString(row.receivedMessageId()),
                timestamp(row.createdTimestamp()),
                timestamp(row.modifiedTimestamp()));
    }

    @JSONRPC2Method("getMirrorNodeClprConnector")
    public ClprMirrorConnectorResponse getMirrorNodeClprConnector(ClprMirrorLookupParams params) throws Exception {
        var query = new MirrorNodeClprConnectorQuery()
                .setChannelId(HexFormat.of().parseHex(params.channelId().orElseThrow()))
                .setConnectorId(HexFormat.of().parseHex(params.connectorId().orElseThrow()));
        var row = query.execute(sdkService.getClient(params.sessionId()));
        var key = row.adminKey() instanceof PublicKey publicKey
                ? new ClprMirrorAdminKey(
                        publicKey.isECDSA() ? "ECDSA_SECP256K1" : "ED25519", encode(publicKey.toBytesRaw()))
                : new ClprMirrorAdminKey(
                        "ProtobufEncoded", encode(row.adminKey().toBytes()));
        return new ClprMirrorConnectorResponse(
                encode(row.connectorId().toByteArray()),
                encode(row.channelId().toByteArray()),
                row.connectorContractId() == null
                        ? null
                        : row.connectorContractId().toString(),
                key,
                Long.toString(row.lockedStake().toTinybars()),
                Long.toUnsignedString(row.inFlightMessageCount()),
                Long.toUnsignedString(row.slashCount()),
                timestamp(row.createdTimestamp()));
    }

    public record ClprMirrorChannelResponse(
            String channelId,
            String chainId,
            String status,
            String verifierContractId,
            String verifierFingerprint,
            String trustAnchorId,
            String nextMessageId,
            String ackedMessageId,
            String receivedMessageId,
            String createdTimestamp,
            String modifiedTimestamp) {}

    public record ClprMirrorAdminKey(String _type, String key) {}

    public record ClprMirrorConnectorResponse(
            String connectorId,
            String channelId,
            String connectorContractId,
            ClprMirrorAdminKey adminKey,
            String lockedStake,
            String inFlightMessageCount,
            String slashCount,
            String createdTimestamp) {}

    private static String timestamp(Instant timestamp) {
        return timestamp.getEpochSecond() + "." + String.format(Locale.ROOT, "%09d", timestamp.getNano());
    }

    private com.hedera.hashgraph.sdk.Status execute(
            Transaction<?> transaction, Optional<CommonTransactionParams> common, String sessionId) throws Exception {
        var client = sdkService.getClient(sessionId);
        transaction.setGrpcDeadline(DEFAULT_GRPC_DEADLINE);
        common.ifPresent(params -> params.fillOutTransaction(transaction, client));
        return transaction.execute(client).getReceipt(client).status;
    }

    private static void applyQueryPayment(Query<?, ?> query, ClprQueryParams params) throws Exception {
        if (params.queryPayment().isPresent()) {
            query.setQueryPayment(queryPayment(params.queryPayment().get(), "queryPayment"));
        }
        if (params.maxQueryPayment().isPresent()) {
            query.setMaxQueryPayment(queryPayment(params.maxQueryPayment().get(), "maxQueryPayment"));
        }
    }

    private static Hbar queryPayment(String value, String name) throws InvalidJSONRPC2RequestException {
        var tinybars = uint64(value, name);
        if (tinybars < 0) {
            throw new InvalidJSONRPC2RequestException(name + " exceeds the signed tinybar range");
        }
        return Hbar.fromTinybars(tinybars);
    }

    static byte[] decode(String hex) throws InvalidJSONRPC2RequestException {
        if (!HEX.matcher(hex).matches()) {
            throw new InvalidJSONRPC2RequestException("expected hex bytes without 0x: " + hex);
        }
        return Hex.decode(hex);
    }

    static String encode(byte[] bytes) {
        return bytes == null ? null : Hex.toHexString(bytes);
    }

    /**
     * Parses an unsigned uint64 decimal string. Values above 2^63-1 come back as negative longs,
     * which is the SDK's bit-preserving uint64 representation.
     */
    static long uint64(String value, String name) throws InvalidJSONRPC2RequestException {
        if (value == null || !UINT.matcher(value).matches()) {
            throw new InvalidJSONRPC2RequestException(name + " must be an unsigned decimal string");
        }
        try {
            return Long.parseUnsignedLong(value);
        } catch (NumberFormatException e) {
            throw new InvalidJSONRPC2RequestException(name + " must fit in 64 unsigned bits");
        }
    }

    private static Key parseKey(String value) {
        try {
            return KeyUtils.getKeyFromString(value);
        } catch (Exception e) {
            return null;
        }
    }
}
