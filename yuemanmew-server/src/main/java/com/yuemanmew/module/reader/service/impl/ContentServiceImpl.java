package com.yuemanmew.module.reader.service.impl;

import com.yuemanmew.infrastructure.storage.FileStorage;
import com.yuemanmew.module.book.service.BookService;
import com.yuemanmew.module.book.vo.BookVO;
import com.yuemanmew.module.reader.service.ContentMeta;
import com.yuemanmew.module.reader.service.ContentService;
import java.io.InputStream;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * Content service implementation: resolves the book via {@link BookService} (cross-module,
 * keeps 2001 semantics) and delegates byte-range streaming to {@link FileStorage}.
 * Storage key equals the business uuid by construction (U1 storage contract).
 */
@Service
public class ContentServiceImpl implements ContentService {

    private final BookService bookService;
    private final FileStorage fileStorage;

    /**
     * Creates the service.
     *
     * @param bookService book lookup (cross-module)
     * @param fileStorage storage abstraction
     */
    public ContentServiceImpl(BookService bookService, FileStorage fileStorage) {
        this.bookService = bookService;
        this.fileStorage = fileStorage;
    }

    @Override
    public ContentMeta open(String uuid) {
        BookVO book = bookService.getByUuid(uuid);
        return new ContentMeta(resolveContentType(book.getFormat()), book.getFileSize());
    }

    @Override
    public InputStream openStream(String uuid, long start, long end) {
        return fileStorage.openStream(uuid, start, end);
    }

    private String resolveContentType(String format) {
        String normalized = format == null ? "" : format.toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "EPUB" -> "application/epub+zip";
            case "PDF" -> "application/pdf";
            case "TXT" -> "text/plain;charset=UTF-8";
            default -> "application/octet-stream";
        };
    }
}
