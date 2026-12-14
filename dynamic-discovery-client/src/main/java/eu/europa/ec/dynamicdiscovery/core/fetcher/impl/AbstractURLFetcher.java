/*
 * #%L
 * dynamic-discovery-cli
 * %%
 * Copyright (C) 2025 - 2025 European Commission | eDelivery | Dynamic Discovery Client
 * %%
 * Licensed under the LGPL, Version 2.1 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * [PROJECT_HOME]\license\lgpl2-1\license.txt or https://www.gnu.org/licenses/old-licenses/lgpl-2.1.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */
package eu.europa.ec.dynamicdiscovery.core.fetcher.impl;

import eu.europa.ec.dynamicdiscovery.core.fetcher.IDocumentFetcher;
import eu.europa.ec.dynamicdiscovery.core.security.ICredentialProvider;
import eu.europa.ec.dynamicdiscovery.core.security.IProxyConfiguration;
import eu.europa.ec.dynamicdiscovery.core.security.impl.JwtCredentials;
import eu.europa.ec.dynamicdiscovery.core.security.impl.JwtTokenCredentialProvider;
import eu.europa.ec.dynamicdiscovery.exception.ConnectionException;
import eu.europa.ec.dynamicdiscovery.exception.DDCRuntimeException;
import eu.europa.ec.dynamicdiscovery.exception.DNSLookupException;
import eu.europa.ec.dynamicdiscovery.exception.TechnicalException;
import eu.europa.ec.dynamicdiscovery.util.IOUtils;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.hc.client5.http.HttpRoute;
import org.apache.hc.client5.http.UnsupportedSchemeException;
import org.apache.hc.client5.http.auth.AuthCache;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.Credentials;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.impl.auth.BasicAuthCache;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.auth.BasicScheme;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.client5.http.routing.HttpRoutePlanner;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.HttpRequest;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLException;
import java.io.*;
import java.net.SocketException;
import java.net.URI;
import java.net.URISyntaxException;

import static org.apache.commons.lang3.StringUtils.lowerCase;


/**
 * Abstract base class for URL fetchers that provides common functionality for fetching documents from URLs.
 * It handles proxy configuration, authentication, and connection management.
 *
 * @author Joze Rihtarsic
 * @since 3.1
 */
public abstract class AbstractURLFetcher implements IDocumentFetcher {
    protected static final Logger LOG = LoggerFactory.getLogger(AbstractURLFetcher.class);

    protected final IProxyConfiguration proxyConfiguration;
    protected final ICredentialProvider credentialProvider;
    protected final HttpRoutePlanner routePlanner;
    protected final HttpClientConnectionManager connectionManager;
    protected final boolean httpSchemeEnabled;
    protected final boolean httpsSchemeEnabled;

    protected AbstractURLFetcher(AbstractFetcherBuilder<?> builder) {
        this.connectionManager = builder.buildHttpClientConnectionManager();
        this.routePlanner = builder.routePlanner;
        this.credentialProvider = builder.credentialProvider;
        this.proxyConfiguration = builder.proxyConfiguration;
        this.httpSchemeEnabled = builder.httpSchemeEnabled;
        this.httpsSchemeEnabled = builder.httpsSchemeEnabled;
    }

    /**
     * Validates that the URI scheme is enabled for this fetcher. The disabled scheme is not registered
     * in the connection socket factory registry, but the http client failure mode for a missing scheme
     * varies between httpclient versions — failing fast here gives a deterministic, clear error.
     *
     * @param documentURI the URI to fetch the document from
     * @throws ConnectionException if the URI scheme is disabled for this fetcher
     */
    protected void validateUriScheme(URI documentURI) throws ConnectionException {
        String scheme = documentURI.getScheme();
        if (!httpSchemeEnabled && Strings.CI.equals(scheme, "http")) {
            throw new ConnectionException("Can not fetch document from URL [" + documentURI + "]: http protocol is not supported!");
        }
        if (!httpsSchemeEnabled && Strings.CI.equals(scheme, "https")) {
            throw new ConnectionException("Can not fetch document from URL [" + documentURI + "]: https protocol is not supported!");
        }
    }


    protected BasicCredentialsProvider buildAuthenticationForTarget(URI targetUri, BasicCredentialsProvider provider) {
        if (credentialProvider == null) {
            LOG.debug("No credential provider set for target url [{}].", targetUri);
            return provider;
        }

        return buildAuthenticationForTarget(
                new HttpHost(targetUri.getScheme(), targetUri.getHost(), targetUri.getPort()),
                credentialProvider.getCredentials(), provider);
    }

    protected CloseableHttpClient createHttpClient(URI documentURI, HttpHost proxyHost) {
        HttpClientBuilder httpClientBuilder = HttpClients.custom()
                .setConnectionManager(connectionManager);
        
        // set authentication for target uri
        BasicCredentialsProvider credentialsProvider = buildAuthenticationForTarget(documentURI, null);
        // set proxy
        if (proxyHost != null &&  proxyConfiguration !=null ) {
            LOG.debug("Fetch data using proxy [{}], for target url [{}].", proxyConfiguration, documentURI);
            Credentials proxyCredentials =  proxyConfiguration.getProxyCredentials();
            // set proxy authentication
            credentialsProvider = buildAuthenticationForTarget(
                    proxyHost,
                    proxyCredentials,
                    credentialsProvider);

            configureProxyToHttoClient(proxyHost, httpClientBuilder);

        } else if (routePlanner != null) {
            LOG.debug("Add custom route planner [{}]", routePlanner);
            httpClientBuilder.setRoutePlanner(routePlanner);
        }


        if (credentialsProvider != null) {
            httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider);
        }
        return httpClientBuilder.build();
    }

    /**
     * Configure the HttpClientBuilder with the proxy settings. If a custom route planner is provided, it will be merged
     * with the proxy configuration to ensure that the proxy is used for the appropriate hosts. If no custom route planner
     * is provided, the proxy will be set directly on the HttpClientBuilder.
     *
     * @param proxyHost        the proxy host to be used for the connection
     * @param httpClientBuilder the HttpClientBuilder to be configured with the proxy settings
     */
    private void configureProxyToHttoClient(HttpHost proxyHost, HttpClientBuilder httpClientBuilder) {
        if (routePlanner == null) {
            LOG.debug("No custom route planner provided, setting proxy [{}] directly to HttpClientBuilder", proxyHost);
            httpClientBuilder.setProxy(proxyHost);
            return;
        }

        LOG.debug("Using custom route planner and merge it with proxy configuration");
        HttpRoutePlanner mergedPlanner = (target, context2) -> {
            // 1. Let your existing planner decide the base route
            HttpRoute baseRoute = routePlanner.determineRoute(target, context2);
            // 2. Apply proxy logic if needed
            if (proxyConfiguration.isNonProxyHost(target.getHostName())) {
                LOG.debug("No proxy required for host [{}]", target);
                 return baseRoute;
            }
            LOG.debug("Proxy [{}] will be used for host [{}]", proxyHost, target);
            return new HttpRoute(
                    baseRoute.getTargetHost(),
                    baseRoute.getLocalAddress(),
                    proxyHost,
                    baseRoute.isSecure()
            );
        };
        httpClientBuilder.setRoutePlanner(mergedPlanner);

    }


    /**
     * Create HttpClientContext for preemptive proxy authentication if proxy is configured and the document URI host is not in the non-proxy hosts list. Otherwise, return null.
     * @param proxyHost the proxy host to be used for the connection
     * @return HttpClientContext with preemptive proxy authentication if proxy is configured and the document URI host is not in the non-proxy hosts list; null otherwise
     */
    protected HttpClientContext createHttpClientContext( HttpHost proxyHost) {

        if (proxyHost == null || proxyConfiguration == null) {
            return null;
        }

        Credentials proxyCredentials =  proxyConfiguration.getProxyCredentials();
        if( proxyCredentials == null) {
            LOG.debug("No proxy credentials provided for proxy host [{}]. No authentication will be set for proxy.", proxyHost);
            return null;
        }
        // set proxy authentication
        BasicCredentialsProvider credentialsProvider = buildAuthenticationForTarget(
                proxyHost,
                proxyCredentials,
                null);

        // some proxy needs a preemptive proxy authentication
        AuthCache authCache = new BasicAuthCache();
        BasicScheme basicAuth = new BasicScheme();
        basicAuth.initPreemptive(proxyCredentials);
        authCache.put(proxyHost, basicAuth);
        HttpClientContext context = HttpClientContext.create();
        context.setAuthCache(authCache);
        context.setCredentialsProvider(credentialsProvider);
        return context;
    }

    /**
     * Build the authentication for the target host. If credentials are provided, they will be added to the BasicCredentialsProvider
     * for the target host. If the target host uses HTTP scheme, a warning will be logged about the unsafe use of credentials.
     * @param targetHost the target host for which the authentication should be built
     * @param credentials the credentials to be used for the authentication; if null, no authentication will be added for the target host
     * @param provider the BasicCredentialsProvider to which the credentials should be added; if null, a new BasicCredentialsProvider will be created
     * @return the BasicCredentialsProvider with the added credentials for the target host or null if no credentials are provided
     */
    protected BasicCredentialsProvider buildAuthenticationForTarget(HttpHost targetHost,
                                                                    Credentials credentials,
                                                                    BasicCredentialsProvider provider) {
        if (credentials == null) {
            LOG.debug("No credential provided for target url [{}].", targetHost);
            return provider;
        }

        if (Strings.CI.equals(targetHost.getSchemeName(), "http")) {
            LOG.debug("Unsafe use of credentials for uri [{}].", targetHost);
        }
        if (provider == null) {
            provider = new BasicCredentialsProvider();
        }

        AuthScope authScope = new AuthScope(targetHost);
        provider.setCredentials(authScope, credentials);
        return provider;
    }

    /**
     * Connect to the SMP server and retrieve the data.
     *
     * @param httpClient  the http client to connect to the SMP server
     * @param httpRequest the http  request configuration
     * @param context     the http client context to use for the connection, can be null if no special context is needed
     * @return the fetcher response containing the data
     * @throws TechnicalException the technical exception
     */
    protected InputStream connect(CloseableHttpClient httpClient, HttpUriRequestBase httpRequest, HttpClientContext context) throws TechnicalException {

        if (credentialProvider instanceof JwtTokenCredentialProvider) {
            JwtCredentials credentials = ((JwtTokenCredentialProvider) credentialProvider).getCredentials();
            httpRequest.setHeader("Authorization", "Bearer " + credentials.getAccessToken());
        }


        HttpClientResponseHandler<InputStream> handler = response -> {
            int status = response.getCode();
            if (status == 200) {
                try (BufferedInputStream bis =
                             new BufferedInputStream(response.getEntity().getContent())) {
                    return toInMemoryInputStrea(bis);
                }
            }
            throw new DDCRuntimeException(
                    "Got Http error code [" + status + "] trying to access SMP URL: ["
                            + getUriFromHttpRequest(httpRequest) + "]" );
        };

        try {
            return context == null
                    ? httpClient.execute(httpRequest, handler)
                    : httpClient.execute(httpRequest, context, handler);

        } catch (DDCRuntimeException ex) {
            throw  ex;
        }
        catch (SSLException exc) {
            LOG.error("TLS error occurred while retrieving [{}]: Error: [{}]",
                    httpRequest.getRequestUri(), ExceptionUtils.getRootCauseMessage(exc), exc);
            throw new ConnectionException(
                    "TLS Error occurred while retrieving [" + httpRequest.getRequestUri() +
                            "]: Error: [" + ExceptionUtils.getRootCauseMessage(exc) + "]",  exc);

        } catch (SocketException | UnsupportedSchemeException exc) {
            LOG.error("Error occurred while retrieving [{}]: Error: [{}]",
                    httpRequest.getRequestUri(), ExceptionUtils.getRootCauseMessage(exc), exc);
            throw new ConnectionException(
                    "Error occurred while retrieving [" + httpRequest.getRequestUri() +
                            "]: Error: [" + ExceptionUtils.getRootCauseMessage(exc) + "]", exc);

        } catch (Exception exc) {
            String message =
                    "It was not able to retrieve data from SMP server using NAPTR record according to OASIS BDX specification.";

            String uri = lowerCase(getUriFromHttpRequest(httpRequest));
            if (Strings.CI.startsWithAny(uri, "http://b-", "https://b-")) {
                message = "It was not able to retrieve data from SMP server using CNAME record according to PEPPOL BUSDOX specification.";
            }

            LOG.error("Error occurred while retrieving [{}]: Error: [{}]",
                    httpRequest.getRequestUri(), ExceptionUtils.getRootCauseMessage(exc), exc);
            throw new DNSLookupException(message, exc);
        }
    }

    /**
     * Convert input stream to in-memory bytearray response. This is used to avoid the need to keep the connection open
     * while processing the data. The input stream is closed after the data is read.
     * <p>
     * The SMP documents are expected to be small, so loading the entire response in memory is acceptable, but
     * future versions may consider using a different approach to avoid loading the entire response in memory.
     *
     * @param inputStream input stream from the document source
     * @return in-memory fetcher response
     * @throws IOException if an I/O error occurs
     */
    protected InputStream toInMemoryInputStrea(InputStream inputStream) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            IOUtils.copy(inputStream, baos);
            return new ByteArrayInputStream(baos.toByteArray());
        }
    }


    public String getUriFromHttpRequest(HttpRequest httpRequest) {
        if (httpRequest == null) {
            return null;
        }
        try {
            return httpRequest.getUri() == null? null: httpRequest.getUri().toString();
        } catch (URISyntaxException e) {
            LOG.error("Error occurred while resolving http get url", e);
        }
        return null;
    }
}
