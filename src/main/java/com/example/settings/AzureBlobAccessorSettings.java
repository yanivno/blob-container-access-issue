package com.example.settings;

import com.azure.storage.blob.BlobServiceClientBuilder;

/**
 * Configuration settings for connecting to Azure Blob Storage.
 *
 * <p>Two authentication strategies are supported:
 * <ol>
 *   <li><b>CredentialsProvider</b> – supply a {@link CredentialsProvider} that injects
 *       credentials into the builder (SAS token, connection-string, account key, etc.).</li>
 *   <li><b>TokenCredential fall-through</b> – when no provider is set, the builder
 *       falls back to {@code azureAccessor.getTokenCredential()} (Managed Identity /
 *       DefaultAzureCredential).</li>
 * </ol>
 */
public class AzureBlobAccessorSettings {

    /**
     * Optional: override the default
     * {@code https://<account>.blob.core.windows.net} endpoint.
     * Useful for Azurite (local emulator) or sovereign clouds.
     */
    private String endpointOverride;

    /** Optional custom credentials strategy. */
    private CredentialsProvider credentialsProvider;

    // ------------------------------------------------------------------ //
    // Nested interface
    // ------------------------------------------------------------------ //

    /**
     * Strategy interface for injecting credentials into a
     * {@link BlobServiceClientBuilder}.
     */
    @FunctionalInterface
    public interface CredentialsProvider {

        /**
         * Called once during client construction.
         *
         * @param builder the builder to configure
         */
        void configure(BlobServiceClientBuilder builder);

        // --- Factory helpers -------------------------------------------

        /** SAS-token based provider. */
        static CredentialsProvider sasToken(String sasToken) {
            return builder -> builder.sasToken(sasToken);
        }

        /** Connection-string based provider. */
        static CredentialsProvider connectionString(String connectionString) {
            return builder -> builder.connectionString(connectionString);
        }
    }

    // ------------------------------------------------------------------ //
    // Constructors
    // ------------------------------------------------------------------ //

    /** Default settings – uses DefaultAzureCredential, standard endpoint. */
    public AzureBlobAccessorSettings() {}

    private AzureBlobAccessorSettings(Builder b) {
        this.endpointOverride    = b.endpointOverride;
        this.credentialsProvider = b.credentialsProvider;
    }

    // ------------------------------------------------------------------ //
    // Fluent builder
    // ------------------------------------------------------------------ //

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String              endpointOverride;
        private CredentialsProvider credentialsProvider;

        public Builder endpointOverride(String endpointOverride) {
            this.endpointOverride = endpointOverride;
            return this;
        }

        public Builder credentialsProvider(CredentialsProvider credentialsProvider) {
            this.credentialsProvider = credentialsProvider;
            return this;
        }

        public AzureBlobAccessorSettings build() {
            return new AzureBlobAccessorSettings(this);
        }
    }

    // ------------------------------------------------------------------ //
    // Getters / setters
    // ------------------------------------------------------------------ //

    public String getEndpointOverride()                   { return endpointOverride; }
    public void   setEndpointOverride(String v)           { endpointOverride = v; }

    public CredentialsProvider getCredentialsProvider()         { return credentialsProvider; }
    public void                setCredentialsProvider(CredentialsProvider v) { credentialsProvider = v; }
}
