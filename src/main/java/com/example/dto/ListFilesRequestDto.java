package com.example.dto;

/**
 * Request parameters for listing blobs.
 *
 * <ul>
 *   <li>{@code prefix} – virtual folder prefix, e.g. {@code "logs/2024/"}</li>
 *   <li>{@code groupingDelimiter} – set to {@code "/"} to enable hierarchy listing
 *       ({@code listBlobsByHierarchy}). Leave blank/null for flat {@code listBlobs}.</li>
 *   <li>{@code batchSize} – page size (Azure default is 5 000).</li>
 *   <li>{@code continuationToken} – opaque token returned by the previous page.</li>
 *   <li>{@code filter} – optional client-side suffix filter, e.g. {@code ".json"}.</li>
 * </ul>
 */
public class ListFilesRequestDto {

    private String  prefix;
    private String  groupingDelimiter;
    private Integer batchSize         = 100;
    private String  continuationToken;
    private String  filter;

    // ------------------------------------------------------------------ //
    // Fluent builder
    // ------------------------------------------------------------------ //

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final ListFilesRequestDto dto = new ListFilesRequestDto();

        public Builder prefix(String prefix)                       { dto.prefix = prefix;                 return this; }
        public Builder groupingDelimiter(String delimiter)         { dto.groupingDelimiter = delimiter;   return this; }
        public Builder batchSize(int size)                         { dto.batchSize = size;                return this; }
        public Builder continuationToken(String token)             { dto.continuationToken = token;       return this; }
        public Builder filter(String filter)                       { dto.filter = filter;                 return this; }
        public ListFilesRequestDto build()                         { return dto; }
    }

    // ------------------------------------------------------------------ //
    // Getters / setters
    // ------------------------------------------------------------------ //

    public String  getPrefix()              { return prefix; }
    public void    setPrefix(String v)      { prefix = v; }

    public String  getGroupingDelimiter()           { return groupingDelimiter; }
    public void    setGroupingDelimiter(String v)   { groupingDelimiter = v; }

    public Integer getBatchSize()           { return batchSize; }
    public void    setBatchSize(Integer v)  { batchSize = v; }

    public String  getContinuationToken()           { return continuationToken; }
    public void    setContinuationToken(String v)   { continuationToken = v; }

    public String  getFilter()              { return filter; }
    public void    setFilter(String v)      { filter = v; }
}
