package com.example.converter;

import com.azure.storage.blob.models.BlobItem;
import com.example.dto.BlobFileDto;
import com.example.dto.ListedFilesDto;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Converts Azure SDK {@link BlobItem} objects into application DTOs.
 */
public final class AzureBlobConverter {

    private AzureBlobConverter() {}

    /**
     * Converts a page of {@link BlobItem}s into a {@link ListedFilesDto}.
     *
     * @param items             raw blob items from the SDK
     * @param containerName     name of the container (for reference)
     * @param continuationToken next-page token (may be null when on the last page)
     * @param filter            optional client-side suffix filter (e.g. ".json")
     */
    public static ListedFilesDto toListedFilesDto(List<BlobItem> items,
                                                  String containerName,
                                                  String continuationToken,
                                                  Optional<String> filter) {

        List<BlobFileDto> files = items.stream()
                .filter(item -> filter
                        .map(f -> item.getName().endsWith(f))
                        .orElse(true))
                .map(AzureBlobConverter::toDto)
                .collect(Collectors.toList());

        return new ListedFilesDto(containerName, files, continuationToken);
    }

    // ------------------------------------------------------------------ //

    private static BlobFileDto toDto(BlobItem item) {
        boolean isVirtualDirectory = Boolean.TRUE.equals(item.isPrefix());

        Long size = null;
        String contentType = null;
        String eTag = null;

        if (!isVirtualDirectory && item.getProperties() != null) {
            size        = item.getProperties().getContentLength();
            contentType = item.getProperties().getContentType();
            eTag        = item.getProperties().getETag();
        }

        return new BlobFileDto(item.getName(), isVirtualDirectory, size, contentType, eTag);
    }
}
