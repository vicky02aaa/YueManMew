package com.yuemanmew.infrastructure.event.events;

import com.yuemanmew.infrastructure.event.DomainEvent;

/** Published after a book has been logically deleted (no consumers in phase 1). */
public class BookDeletedEvent extends DomainEvent {

    private final String bookUuid;
    private final String title;

    /**
     * Creates the event.
     *
     * @param bookUuid business uuid of the deleted book
     * @param title    book title
     */
    public BookDeletedEvent(String bookUuid, String title) {
        this.bookUuid = bookUuid;
        this.title = title;
    }

    /** @return business uuid of the deleted book */
    public String getBookUuid() {
        return bookUuid;
    }

    /** @return book title */
    public String getTitle() {
        return title;
    }
}
