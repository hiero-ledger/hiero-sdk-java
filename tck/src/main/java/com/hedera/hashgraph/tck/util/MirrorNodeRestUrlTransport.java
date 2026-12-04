// SPDX-License-Identifier: Apache-2.0
package com.hedera.hashgraph.tck.util;

import com.hedera.hashgraph.sdk.Cancellation;
import com.hedera.hashgraph.sdk.Client;
import com.hedera.hashgraph.sdk.DefaultHttpTransport;
import com.hedera.hashgraph.sdk.HttpRequest;
import com.hedera.hashgraph.sdk.HttpResponse;
import com.hedera.hashgraph.sdk.HttpTransport;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.jspecify.annotations.Nullable;

/**
 * Sends a client's mirror node REST calls to the TCK {@code setup} parameter {@code mirrorNodeRestUrl} instead of
 * the base URL the SDK resolved, and changes nothing else.
 *
 * <p>The SDK resolves its own base URL (a fixed port per endpoint family on a local network), so an injected
 * transport is the only public way to reach an arbitrary URL. This one delegates to the SDK's
 * {@link DefaultHttpTransport}, the transport a {@link Client} builds by default. Retry, {@code Retry-After},
 * deadlines and pagination stay in the SDK above it; redirects, body limits and default headers stay in
 * {@link DefaultHttpTransport} below it.
 */
public final class MirrorNodeRestUrlTransport implements HttpTransport {
    /** The path prefix of every mirror node REST URL the SDK builds. */
    private static final String API_PREFIX = "/api/v1";

    private final String baseUrl;
    private final HttpTransport inner;

    private MirrorNodeRestUrlTransport(final String baseUrl, final HttpTransport inner) {
        this.baseUrl = baseUrl;
        this.inner = inner;
    }

    /**
     * Validate {@code mirrorNodeRestUrl}. {@code setup} calls this before it creates a client, so a rejected value
     * leaves nothing open.
     *
     * @param value the parameter as sent
     * @return the URL without trailing slashes
     * @throws IllegalArgumentException if it is not an absolute http or https URL without a query or fragment
     */
    public static String parseBaseUrl(final String value) {
        final URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("mirrorNodeRestUrl must be an absolute URL, got \"" + value + "\"", e);
        }
        if (!uri.isAbsolute() || uri.getHost() == null) {
            throw new IllegalArgumentException("mirrorNodeRestUrl must be an absolute URL, got \"" + value + "\"");
        }
        final String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("mirrorNodeRestUrl must use http or https, got \"" + value + "\"");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "mirrorNodeRestUrl must not carry a query or fragment, got \"" + value + "\"");
        }

        return (scheme + value.substring(scheme.length())).replaceAll("/+$", "");
    }

    /**
     * Route every mirror node REST call {@code client} makes to {@code baseUrl}.
     *
     * @param client a client no mirror node REST call has gone through yet
     * @param baseUrl a value returned by {@link #parseBaseUrl}
     */
    public static void apply(final Client client, final String baseUrl) {
        final var config = client.getMirrorNodeHttpConfig();
        client.setMirrorNodeHttpConfig(config.withTransport(new MirrorNodeRestUrlTransport(
                baseUrl, DefaultHttpTransport.create(config.getTransportConfiguration()))));
    }

    /**
     * Close the transport {@link #apply} injected into {@code client}, if any. {@link Client#close()} never closes
     * an injected transport.
     *
     * @param client the client, or null
     */
    public static void close(@Nullable final Client client) {
        if (client != null
                && client.getMirrorNodeHttpConfig().getTransport() instanceof MirrorNodeRestUrlTransport transport) {
            transport.close(Duration.ZERO);
        }
    }

    @Override
    public CompletionStage<HttpResponse> roundTrip(final HttpRequest request, final Cancellation cancellation) {
        final HttpRequest rebased;
        try {
            var copy = HttpRequest.create(request.getMethod(), rebase(request.getUrl()))
                    .withHeaders(request.getHeaders())
                    .withDeadline(request.getDeadline());
            final byte[] body = request.getBody();
            final String contentType = request.getContentType();
            if (body != null && contentType != null) {
                copy = copy.withBody(body, contentType);
            }
            rebased = copy;
        } catch (RuntimeException e) {
            // HttpTransport.roundTrip never throws.
            return CompletableFuture.failedFuture(e);
        }

        return inner.roundTrip(rebased, cancellation);
    }

    @Override
    public void close(final Duration closeTimeout) {
        inner.close(closeTimeout);
    }

    /** Keep the path after {@code /api/v1} and the query, and swap the rest for {@link #baseUrl}. */
    private String rebase(final String requestUrl) {
        final URI uri = URI.create(requestUrl);
        String path = uri.getRawPath();
        final int at = path.indexOf(API_PREFIX);
        if (at >= 0) {
            path = path.substring(at + API_PREFIX.length());
        }
        final String query = uri.getRawQuery();

        return baseUrl + path + (query == null ? "" : "?" + query);
    }
}
