package com.yuemanmew.module.book.vo;

import java.time.LocalDateTime;
import lombok.Data;

/**
 * Whitelisted book view object returned to clients. Internal fields
 * ({@code storagePath}, {@code traceId}) are deliberately not exposed.
 * Mirrors the front-end {@code BookVO} type in {@code types/book.d.ts}.
 */
@Data
public class BookVO {

    /** Numeric primary key, stringified to avoid JS precision loss. */
    private String id;

    /** Business uuid. */
    private String uuid;

    /** Book title. */
    private String title;

    /** Book author. */
    private String author;

    /** Format name (EPUB/PDF/TXT...), serialized as a string for the front-end. */
    private String format;

    /** File byte size. */
    private Long fileSize;

    /** Detected original encoding (TXT only). */
    private String encoding;

    /** Page count (PDF) or chapter count (EPUB/TXT), may be null. */
    private Integer pageCount;

    /** Creation time (UTC). */
    private LocalDateTime createdAt;
}
