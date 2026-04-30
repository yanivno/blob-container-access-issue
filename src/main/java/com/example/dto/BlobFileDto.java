package com.example.dto;

/**
 * Represents a single blob item returned from the listing.
 *
 * <p>For hierarchy listings, {@code isPrefix} will be {@code true} for
 * virtual directory entries (blobs whose names end with the delimiter).
 */
public class BlobFileDto {

    private String  name;
    private boolean prefix;    // true = virtual directory (prefix entry)
    private Long    sizeBytes;
    private String  contentType;
    private String  eTag;

    public BlobFileDto() {}

    public BlobFileDto(String name, boolean prefix, Long sizeBytes,
                       String contentType, String eTag) {
        this.name        = name;
        this.prefix      = prefix;
        this.sizeBytes   = sizeBytes;
        this.contentType = contentType;
        this.eTag        = eTag;
    }

    public String  getName()                  { return name; }
    public void    setName(String v)          { name = v; }

    public boolean isPrefix()                 { return prefix; }
    public void    setPrefix(boolean v)       { prefix = v; }

    public Long    getSizeBytes()             { return sizeBytes; }
    public void    setSizeBytes(Long v)       { sizeBytes = v; }

    public String  getContentType()           { return contentType; }
    public void    setContentType(String v)   { contentType = v; }

    public String  getETag()                  { return eTag; }
    public void    setETag(String v)          { eTag = v; }

    @Override
    public String toString() {
        return String.format("BlobFileDto{name='%s', isPrefix=%s, sizeBytes=%s}",
                name, prefix, sizeBytes);
    }
}
