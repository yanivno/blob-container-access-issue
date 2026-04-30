package com.example.accessor;

import com.azure.core.http.netty.NettyAsyncHttpClientBuilder;
import com.azure.core.http.policy.RetryOptions;
import com.azure.core.http.policy.ExponentialBackoffOptions;
import com.azure.core.util.logging.ClientLogger;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.core.http.rest.PagedIterable;
import com.azure.core.http.rest.PagedResponse;
import com.example.config.AzureAccessor;
import com.example.converter.AzureBlobConverter;
import com.example.dto.ListFilesRequestDto;
import com.example.dto.ListedFilesDto;
import com.example.settings.AzureBlobAccessorSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;

/**
 * Reads blobs from Azure Blob Storage.
 *
 * <h2>Resilience notes (ClosedChannelException / SSL handshake errors)</h2>
 * <ul>
 *   <li>The Netty HTTP client is configured with explicit
 *       {@code connectTimeout} and {@code responseTimeout} so connections
 *       don't hang and requests complete in predictable time.</li>
 *   <li>Exponential-backoff retry with up to {@value #MAX_RETRIES} attempts is
 *       applied at the SDK level, covering transient SSL failures.</li>
 *   <li>TLS 1.2+ is enforced via the JVM flag
 *       {@code -Djdk.tls.client.protocols=TLSv1.2,TLSv1.3} (see README).</li>
 * </ul>
 */
public class AzureBlobReader {

    private static final Logger log = LoggerFactory.getLogger(AzureBlobReader.class);

    private static final String AZURE_STORAGE_ENDPOINT_TEMPLATE = "https://%s.blob.core.windows.net";
    private static final int    MAX_RETRIES                     = 4;

    private final String             storageAccountName;
    private final AzureAccessor      azureAccessor;
    private final BlobServiceClient  blobServiceClient;
    private final String             containerName;

    // ------------------------------------------------------------------ //
    // Construction
    // ------------------------------------------------------------------ //

    /**
     * Creates an {@code AzureBlobReader} with default settings
     * (DefaultAzureCredential, standard endpoint, resilient Netty client).
     *
     * @param storageAccountName Azure storage account name (not the full URL)
     * @param containerName      target container
     */
    public AzureBlobReader(String storageAccountName, String containerName) {
        this(storageAccountName, containerName,
                AzureBlobAccessorSettings.builder().build(),
                new AzureAccessor());
    }

    /**
     * Creates an {@code AzureBlobReader} with explicit settings.
     *
     * @param storageAccountName Azure storage account name
     * @param containerName      target container
     * @param settings           connection / credential settings
     * @param azureAccessor      token-credential provider (used when
     *                           {@link AzureBlobAccessorSettings#getCredentialsProvider()} is null)
     */
    public AzureBlobReader(String storageAccountName,
                           String containerName,
                           AzureBlobAccessorSettings settings,
                           AzureAccessor azureAccessor) {
        this.storageAccountName = storageAccountName;
        this.containerName      = containerName;
        this.azureAccessor      = azureAccessor;
        this.blobServiceClient  = createBuilder(settings).buildClient();
    }

    // ------------------------------------------------------------------ //
    // Builder factory  (matches original production code)
    // ------------------------------------------------------------------ //

    /**
     * Builds a {@link BlobServiceClientBuilder} from the given settings.
     *
 * <p>Key resilience additions vs. the default SDK client:
 * <ul>
 *   <li>Netty connect and response timeouts (prevent hangs on stale connections)</li>
 *   <li>Exponential backoff retry (up to {@value #MAX_RETRIES} retries)</li>
 * </ul>
     */
    private BlobServiceClientBuilder createBuilder(AzureBlobAccessorSettings settings) {

        String endpoint = Optional.ofNullable(settings.getEndpointOverride())
                .orElse(String.format(AZURE_STORAGE_ENDPOINT_TEMPLATE, storageAccountName));

        log.debug("Building BlobServiceClient for endpoint={}", endpoint);

         // ---- Resilient Netty HTTP client --------------------------------
         var nettyClient = new NettyAsyncHttpClientBuilder()
                 // Set connection and response timeouts for resiliency
                 .connectTimeout(Duration.ofSeconds(10))
                 .responseTimeout(Duration.ofSeconds(60))
                 .build();

        // ---- Retry policy -----------------------------------------------
        var retryOptions = new RetryOptions(
                new ExponentialBackoffOptions()
                        .setMaxRetries(MAX_RETRIES)
                        .setBaseDelay(Duration.ofMillis(500))
                        .setMaxDelay(Duration.ofSeconds(30))
        );

        BlobServiceClientBuilder builder = new BlobServiceClientBuilder()
                .endpoint(endpoint)
                .httpClient(nettyClient)
                .retryOptions(retryOptions);

        // ---- Credentials ------------------------------------------------
        Optional.ofNullable(settings.getCredentialsProvider())
                .ifPresentOrElse(
                        provider -> provider.configure(builder),
                        () -> builder.credential(azureAccessor.getTokenCredential())
                );

        return builder;
    }

    // ------------------------------------------------------------------ //
    // Container client
    // ------------------------------------------------------------------ //

    /**
     * Returns a {@link BlobContainerClient} for the configured container.
     * This is a lightweight call; no network I/O occurs here.
     */
    protected BlobContainerClient getBlobContainerClient() {
        return blobServiceClient.getBlobContainerClient(containerName);
    }

    /**
     * Returns a {@link BlobContainerClient} for an arbitrary container.
     */
    protected BlobContainerClient getBlobContainerClient(String targetContainer) {
        return blobServiceClient.getBlobContainerClient(targetContainer);
    }

    // ------------------------------------------------------------------ //
    // Listing
    // ------------------------------------------------------------------ //

    /**
     * Lists one page of blobs according to the supplied request.
     *
     * <ul>
     *   <li>When {@link ListFilesRequestDto#getGroupingDelimiter()} is blank/null,
     *       {@code listBlobs} (flat listing) is used.</li>
     *   <li>When a delimiter is set (e.g. {@code "/"}), {@code listBlobsByHierarchy}
     *       is used and virtual directory entries are included in the result with
     *       {@link com.example.dto.BlobFileDto#isPrefix()} == {@code true}.</li>
     *   <li>Pass {@link ListFilesRequestDto#getContinuationToken()} from the previous
     *       response to retrieve the next page.</li>
     * </ul>
     *
     * @param request listing parameters
     * @return one page of results
     */
    public ListedFilesDto listFiles(ListFilesRequestDto request) {

        log.debug("Listing blobs: container={}, prefix={}, delimiter={}, batchSize={}",
                containerName,
                request.getPrefix(),
                request.getGroupingDelimiter(),
                request.getBatchSize());

        ListBlobsOptions options = new ListBlobsOptions()
                .setPrefix(request.getPrefix())
                .setMaxResultsPerPage(request.getBatchSize());

        // Choose flat vs. hierarchical listing
        PagedIterable<BlobItem> pagedIterable;
        String delimiter = request.getGroupingDelimiter();

        if (delimiter == null || delimiter.isBlank()) {
            pagedIterable = getBlobContainerClient().listBlobs(options, null);
        } else {
            pagedIterable = getBlobContainerClient()
                    .listBlobsByHierarchy(delimiter, options, null);
        }

        // Honour continuation token for paging
        Iterable<PagedResponse<BlobItem>> pages = request.getContinuationToken() != null
                ? pagedIterable.iterableByPage(request.getContinuationToken())
                : pagedIterable.iterableByPage();

        // Consume exactly one page
        try (PagedResponse<BlobItem> page = pages.iterator().next()) {

            String nextToken = page.getContinuationToken();
            log.debug("Page returned {} items, nextToken={}",
                    page.getValue().size(), nextToken != null ? "<present>" : "null");

            return AzureBlobConverter.toListedFilesDto(
                    page.getValue(),
                    containerName,
                    nextToken,
                    Optional.ofNullable(request.getFilter())
            );
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to list blobs in container '" + containerName + "': " + e.getMessage(), e);
        }
    }

    /**
     * Convenience: fetches ALL pages and returns a combined result.
     *
     * <p><b>Warning:</b> use only when the total result set is bounded.
     * For large containers, use {@link #listFiles(ListFilesRequestDto)} with
     * continuation tokens instead.
     */
    public ListedFilesDto listAllFiles(ListFilesRequestDto request) {
        ListedFilesDto result = listFiles(request);

        while (result.hasMore()) {
            ListFilesRequestDto nextRequest = ListFilesRequestDto.builder()
                    .prefix(request.getPrefix())
                    .groupingDelimiter(request.getGroupingDelimiter())
                    .batchSize(request.getBatchSize())
                    .filter(request.getFilter())
                    .continuationToken(result.getNextContinuationToken())
                    .build();

            ListedFilesDto nextPage = listFiles(nextRequest);
            result.getFiles().addAll(nextPage.getFiles());
            result.setNextContinuationToken(nextPage.getNextContinuationToken());
        }

        return result;
    }
}
