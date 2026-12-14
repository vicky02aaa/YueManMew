package com.yuemanmew.infrastructure.event.events;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.yuemanmew.infrastructure.event.DomainEvent;
import com.yuemanmew.module.book.enums.BookFormat;
import java.io.IOException;

/** Published after a book has been validated, stored and persisted. */
public class BookUploadedEvent extends DomainEvent {

    private final String bookUuid;
    private final String title;

    @JsonSerialize(using = BookFormatNameSerializer.class)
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

    /** @return book format (serialized as its enum name string per the event contract) */
    public BookFormat getFormat() {
        return format;
    }

    /**
     * Serializes {@link BookFormat} as its enum name string, overriding the
     * numeric {@code @JsonValue} used for database-backed entity serialization.
     */
    public static final class BookFormatNameSerializer extends JsonSerializer<BookFormat> {

        @Override
        public void serialize(BookFormat value, JsonGenerator generator, SerializerProvider provider)
                throws IOException {
            generator.writeString(value.name());
        }
    }
}
