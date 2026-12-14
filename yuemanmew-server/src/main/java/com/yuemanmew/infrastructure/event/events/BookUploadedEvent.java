package com.yuemanmew.infrastructure.event.events;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.yuemanmew.infrastructure.event.DomainEvent;
import com.yuemanmew.module.book.enums.BookFormat;

/** Published after a book has been validated, stored and persisted. */
public class BookUploadedEvent extends DomainEvent {

    private final String bookUuid;
    private final String title;

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private final BookFormat format;

    /**
     * Creates the event.
     *
     * @param bookUuid business uuid of the new book
     * @param title    resolved book title
     * @param format   book format
     */
    public BookUploadedEvent(String bookUuid, String title, BookFormat format) {
        this.bookUuid = bookUuid;
        this.title = title;
        this.format = format;
    }

    /** @return business uuid of the new book */
    public String getBookUuid() {
        return bookUuid;
    }

    /** @return resolved book title */
    public String getTitle() {
        return title;
    }

    /** @return book format (serialized as its enum name string) */
    public BookFormat getFormat() {
        return format;
    }
}
