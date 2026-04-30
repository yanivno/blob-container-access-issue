package com.example.dto;

import java.util.List;

/**
 * One page of blob listing results plus an optional continuation token.
 *
 * <p>When {@code nextContinuationToken} is non-null there are more pages;
 * pass it back in the next {@link ListFilesRequestDto#getContinuationToken()}.
 */
public class ListedFilesDto {

    private String           containerName;
    private List<BlobFileDto> files;
    private String           nextContinuationToken;

    public ListedFilesDto() {}

    public ListedFilesDto(String containerName,
                          List<BlobFileDto> files,
                          String nextContinuationToken) {
        this.containerName         = containerName;
        this.files                 = files;
        this.nextContinuationToken = nextContinuationToken;
    }

    public String             getContainerName()              { return containerName; }
    public void               setContainerName(String v)      { containerName = v; }

    public List<BlobFileDto>  getFiles()                      { return files; }
    public void               setFiles(List<BlobFileDto> v)   { files = v; }

    public String             getNextContinuationToken()      { return nextContinuationToken; }
    public void               setNextContinuationToken(String v) { nextContinuationToken = v; }

    public boolean            hasMore()                       { return nextContinuationToken != null; }

    @Override
    public String toString() {
        return String.format(
                "ListedFilesDto{container='%s', count=%d, hasMore=%s}",
                containerName, files == null ? 0 : files.size(), hasMore());
    }
}
