package com.example.config;

import com.azure.core.credential.TokenCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;

/**
 * Provides a {@link TokenCredential} for authenticating with Azure services.
 *
 * <p>By default, {@link com.azure.identity.DefaultAzureCredential} is used,
 * which tries (in order):
 * <ol>
 *   <li>Environment variables ({@code AZURE_CLIENT_ID}, {@code AZURE_CLIENT_SECRET}, …)</li>
 *   <li>Workload Identity</li>
 *   <li>Managed Identity</li>
 *   <li>Azure CLI ({@code az login})</li>
 *   <li>Azure Developer CLI</li>
 * </ol>
 *
 * <p>For local development, running {@code az login} is the easiest way to authenticate.
 */
public class AzureAccessor {

    private final TokenCredential tokenCredential;

    public AzureAccessor() {
        this.tokenCredential = new DefaultAzureCredentialBuilder().build();
    }

    /** Supply a custom credential (useful for tests / non-default auth). */
    public AzureAccessor(TokenCredential tokenCredential) {
        this.tokenCredential = tokenCredential;
    }

    public TokenCredential getTokenCredential() {
        return tokenCredential;
    }
}
