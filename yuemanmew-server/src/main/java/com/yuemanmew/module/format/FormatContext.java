package com.yuemanmew.module.format;

import com.yuemanmew.module.book.enums.BookFormat;
import java.io.InputStream;

/** Processing context handed to {@link FormatHandler#handle(FormatContext)}. */
public class FormatContext {

    private final InputStream content;
    private final BookFormat detectedFormat;
    private final String originalFileName;
    private final long fileSize;

    /**
     * Creates the context.
     *
     * @param content          fresh content stream (owned by the handler)
     * @param detectedFormat   format detected by FileMagicUtil
     * @param originalFileName original upload file name
     * @param fileSize         original upload byte size
     */
    public FormatContext(InputStream content, BookFormat detectedFormat, String originalFileName, long fileSize) {
        this.content = content;
        this.detectedFormat = detectedFormat;
        this.originalFileName = originalFileName;
        this.fileSize = fileSize;
    }

    /** @return fresh content stream */
    public InputStream getContent() {
        return content;
    }

    /** @return detected format */
    public BookFormat getDetectedFormat() {
        return detectedFormat;
    }

    /** @return original upload file name */
    public String getOriginalFileName() {
        return originalFileName;
    }

    /** @return original upload byte size */
    public long getFileSize() {
        return fileSize;
    }
}
