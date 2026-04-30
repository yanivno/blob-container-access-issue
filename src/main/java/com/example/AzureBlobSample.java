package com.example;

import com.example.accessor.AzureBlobReader;
import com.example.dto.BlobFileDto;
import com.example.dto.ListFilesRequestDto;
import com.example.dto.ListedFilesDto;
import com.example.settings.AzureBlobAccessorSettings;
import com.example.config.AzureAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runnable sample demonstrating:
 *
 * <ol>
 *   <li>Building a {@code BlobServiceClient} via {@code AzureBlobReader}</li>
 *   <li>Flat {@code listBlobs} (no delimiter)</li>
 *   <li>Hierarchical {@code listBlobsByHierarchy} (delimiter = "/")</li>
 *   <li>Prefix filtering</li>
 *   <li>Client-side suffix filter</li>
 *   <li>Manual continuation-token paging</li>
 *   <li>Full "list all pages" convenience method</li>
 * </ol>
 *
 * <h2>Authentication</h2>
 * The sample uses {@link com.azure.identity.DefaultAzureCredential}.
 * The simplest local setup is:
 * <pre>
 *   az login
 * </pre>
 * Alternatively, provide a SAS token or connection string via
 * {@link AzureBlobAccessorSettings.CredentialsProvider}.
 *
 * <h2>Running</h2>
 * <pre>
 *   # Build fat-jar
 *   mvn clean package -q
 *
 *   # Run (TLS 1.2+ forced, recommended)
 *   java -Djdk.tls.client.protocols=TLSv1.2,TLSv1.3 \
 *        -jar target/azure-blob-sample-1.0.0.jar \
 *        &lt;storageAccount&gt; &lt;container&gt; [prefix] [delimiter]
 * </pre>
 */
public class AzureBlobSample {

    private static final Logger log = LoggerFactory.getLogger(AzureBlobSample.class);

    public static void main(String[] args) {

        // ---- Parse CLI arguments ----------------------------------------
        if (args.length < 2) {
            System.err.println("""
                    Usage: java -jar azure-blob-sample-1.0.0.jar \\
                           <storageAccountName> <containerName> [prefix] [delimiter]

                    Examples:
                      java -jar ... myaccount mycontainer
                      java -jar ... myaccount mycontainer logs/
                      java -jar ... myaccount mycontainer logs/ /
                    """);
            System.exit(1);
        }

        String storageAccount = args[0];
        String container      = args[1];
        String prefix         = args.length > 2 ? args[2] : null;
        String delimiter      = args.length > 3 ? args[3] : null;

        log.info("=== Azure Blob Listing Sample ===");
        log.info("Account   : {}", storageAccount);
        log.info("Container : {}", container);
        log.info("Prefix    : {}", prefix);
        log.info("Delimiter : {}", delimiter);

        // ---- Option A: DefaultAzureCredential (az login / Managed Identity)
        AzureBlobReader readerDefault = new AzureBlobReader(storageAccount, container);

        // ---- Option B: SAS token ----------------------------------------
        // String sasToken = System.getenv("AZURE_SAS_TOKEN");
        // AzureBlobAccessorSettings settingsSas = AzureBlobAccessorSettings.builder()
        //         .credentialsProvider(
        //                 AzureBlobAccessorSettings.CredentialsProvider.sasToken(sasToken))
        //         .build();
        // AzureBlobReader readerSas = new AzureBlobReader(storageAccount, container,
        //         settingsSas, new AzureAccessor());

        // ---- Option C: Connection string --------------------------------
        // String connStr = System.getenv("AZURE_STORAGE_CONNECTION_STRING");
        // AzureBlobAccessorSettings settingsConn = AzureBlobAccessorSettings.builder()
        //         .credentialsProvider(
        //                 AzureBlobAccessorSettings.CredentialsProvider.connectionString(connStr))
        //         .build();
        // AzureBlobReader readerConn = new AzureBlobReader(storageAccount, container,
        //         settingsConn, new AzureAccessor());

        // ---- Option D: Azurite (local emulator) -------------------------
        // AzureBlobAccessorSettings settingsAzurite = AzureBlobAccessorSettings.builder()
        //         .endpointOverride("http://127.0.0.1:10000/devstoreaccount1")
        //         .credentialsProvider(AzureBlobAccessorSettings.CredentialsProvider
        //                 .connectionString("UseDevelopmentStorage=true"))
        //         .build();
        // AzureBlobReader readerAzurite = new AzureBlobReader("devstoreaccount1", container,
        //         settingsAzurite, new AzureAccessor());

        // ================================================================ //
        // Demo 1 – Flat listing (no delimiter)
        // ================================================================ //
        System.out.println("\n--- DEMO 1: Flat listBlobs (no delimiter) ---");
        ListFilesRequestDto flatRequest = ListFilesRequestDto.builder()
                .prefix(prefix)
                .batchSize(10)
                .build();

        ListedFilesDto flatPage = readerDefault.listFiles(flatRequest);
        printPage(flatPage);

        // ================================================================ //
        // Demo 2 – Hierarchical listing (delimiter = "/")
        // ================================================================ //
        if (delimiter != null) {
            System.out.println("\n--- DEMO 2: Hierarchical listBlobsByHierarchy (delimiter='" + delimiter + "') ---");
            ListFilesRequestDto hierRequest = ListFilesRequestDto.builder()
                    .prefix(prefix)
                    .groupingDelimiter(delimiter)
                    .batchSize(10)
                    .build();

            ListedFilesDto hierPage = readerDefault.listFiles(hierRequest);
            printPage(hierPage);
        }

        // ================================================================ //
        // Demo 3 – Manual pagination with continuation tokens
        // ================================================================ //
        System.out.println("\n--- DEMO 3: Manual pagination ---");
        ListFilesRequestDto pageRequest = ListFilesRequestDto.builder()
                .prefix(prefix)
                .groupingDelimiter(delimiter)
                .batchSize(5)   // small page to exercise pagination
                .build();

        int pageNum = 1;
        ListedFilesDto currentPage = readerDefault.listFiles(pageRequest);

        while (true) {
            System.out.printf("  Page %d: %d items%n", pageNum, currentPage.getFiles().size());
            currentPage.getFiles().forEach(f ->
                    System.out.printf("    [%s] %s%n", f.isPrefix() ? "DIR" : "FILE", f.getName()));

            if (!currentPage.hasMore()) break;

            // Build next-page request using the continuation token
            pageRequest = ListFilesRequestDto.builder()
                    .prefix(prefix)
                    .groupingDelimiter(delimiter)
                    .batchSize(5)
                    .continuationToken(currentPage.getNextContinuationToken())
                    .build();

            currentPage = readerDefault.listFiles(pageRequest);
            pageNum++;
        }
        System.out.printf("  Done — %d pages total%n", pageNum);

        // ================================================================ //
        // Demo 4 – Client-side suffix filter
        // ================================================================ //
        System.out.println("\n--- DEMO 4: Client-side suffix filter (*.json) ---");
        ListFilesRequestDto filteredRequest = ListFilesRequestDto.builder()
                .prefix(prefix)
                .batchSize(50)
                .filter(".json")
                .build();

        ListedFilesDto filteredPage = readerDefault.listFiles(filteredRequest);
        printPage(filteredPage);

        // ================================================================ //
        // Demo 5 – listAllFiles (auto-paginate)
        // ================================================================ //
        System.out.println("\n--- DEMO 5: listAllFiles (auto-paginate all pages) ---");
        ListFilesRequestDto allRequest = ListFilesRequestDto.builder()
                .prefix(prefix)
                .groupingDelimiter(delimiter)
                .batchSize(10)
                .build();

        ListedFilesDto all = readerDefault.listAllFiles(allRequest);
        System.out.printf("  Total blobs found: %d%n", all.getFiles().size());
    }

    // ------------------------------------------------------------------ //

    private static void printPage(ListedFilesDto page) {
        System.out.printf("  Container : %s%n", page.getContainerName());
        System.out.printf("  Count     : %d%n", page.getFiles().size());
        System.out.printf("  HasMore   : %s%n", page.hasMore());
        page.getFiles().forEach(f ->
                System.out.printf("    [%s] %s  (%s bytes)%n",
                        f.isPrefix() ? "DIR " : "FILE",
                        f.getName(),
                        f.getSizeBytes() != null ? f.getSizeBytes() : "-"));
    }
}
