# Azure Blob Storage – Listing Sample

Demonstrates `listBlobs` and `listBlobsByHierarchy` with the Azure Java SDK,
including resilience fixes for `ClosedChannelException` / SSL-handshake failures.

---

## Project structure

```
azure-blob-sample/
├── pom.xml
└── src/main/java/com/example/
    ├── AzureBlobSample.java              ← main entry point (5 demos)
    ├── accessor/
    │   └── AzureBlobReader.java          ← core listing logic
    ├── config/
    │   └── AzureAccessor.java            ← DefaultAzureCredential wrapper
    ├── converter/
    │   └── AzureBlobConverter.java       ← BlobItem → DTO mapping
    ├── dto/
    │   ├── BlobFileDto.java
    │   ├── ListedFilesDto.java
    │   └── ListFilesRequestDto.java
    └── settings/
        └── AzureBlobAccessorSettings.java
```

---

## Prerequisites

| Requirement         | Version      |
|---------------------|--------------|
| Java                | 17 or later  |
| Maven               | 3.8+         |
| Azure CLI (optional)| any          |

---

## Build

```bash
mvn clean package -q
# → target/azure-blob-sample-1.0.0.jar  (fat-jar, ~35 MB)
```

---

## Run

```bash
java -Djdk.tls.client.protocols=TLSv1.2,TLSv1.3 \
     -jar target/azure-blob-sample-1.0.0.jar \
     <storageAccountName> <containerName> [prefix] [delimiter]
```

### Examples

```bash
# Flat listing of entire container
java -jar target/azure-blob-sample-1.0.0.jar myaccount mycontainer

# Hierarchical listing under the "logs/2024/" prefix
java -jar target/azure-blob-sample-1.0.0.jar myaccount mycontainer logs/2024/ /
```

---

## Authentication options

### 1. Azure CLI (easiest for local dev)
```bash
az login
# Then run the jar – DefaultAzureCredential picks up the CLI token automatically
```

### 2. SAS token
Uncomment the **Option B** block in `AzureBlobSample.java` and set:
```bash
export AZURE_SAS_TOKEN="?sv=2023-01-03&..."
```

### 3. Storage connection string
Uncomment the **Option C** block and set:
```bash
export AZURE_STORAGE_CONNECTION_STRING="DefaultEndpointsProtocol=https;AccountName=..."
```

### 4. Service principal (CI/CD)
```bash
export AZURE_TENANT_ID=...
export AZURE_CLIENT_ID=...
export AZURE_CLIENT_SECRET=...
```
`DefaultAzureCredential` picks these up automatically.

### 5. Azurite (local emulator)
Uncomment the **Option D** block in `AzureBlobSample.java`. No other config needed.

---

## Resilience fixes for ClosedChannelException

The `AzureBlobReader.createBuilder()` method applies the following mitigations:

| Problem | Fix applied |
|---|---|
| Stale Netty connection fails SSL handshake | `connectionIdleTimeout(30s)` on the Netty client |
| Transient network blip | Exponential-backoff retry: 4 retries, 500 ms base delay |
| TLS version mismatch (JDK < 11) | JVM flag `-Djdk.tls.client.protocols=TLSv1.2,TLSv1.3` |
| Dynatrace agent wrapping `Mono.block()` | Exclude `com.azure` from Dynatrace instrumentation config |

### Dynatrace exclusion (if applicable)

In your `dynatrace.conf` or OneAgent environment configuration, add:

```
[instrumentation]
  blacklistPackages = com.azure.core,com.azure.storage
```

---

## Key API patterns

### Flat listing
```java
PagedIterable<BlobItem> blobs = containerClient.listBlobs(options, null);
```

### Hierarchical listing (virtual directories)
```java
PagedIterable<BlobItem> blobs =
    containerClient.listBlobsByHierarchy("/", options, null);
// Items where item.isPrefix() == true are virtual directory entries
```

### One-page consumption with continuation token
```java
Iterable<PagedResponse<BlobItem>> pages = token != null
    ? blobs.iterableByPage(token)
    : blobs.iterableByPage();

try (PagedResponse<BlobItem> page = pages.iterator().next()) {
    List<BlobItem> items = page.getValue();
    String nextToken    = page.getContinuationToken(); // null → last page
}
```

---

## Demos in AzureBlobSample.java

| # | Description |
|---|---|
| 1 | Flat `listBlobs` (no delimiter) |
| 2 | Hierarchical `listBlobsByHierarchy` |
| 3 | Manual pagination with continuation tokens |
| 4 | Client-side suffix filter (`.json`) |
| 5 | Auto-paginate all pages via `listAllFiles()` |
