package com.yuemanmew.module.format;

import com.yuemanmew.module.book.enums.BookFormat;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Collects every {@link FormatHandler} bean at startup and indexes them by format.
 * Adding a format requires zero changes here or in the service layer.
 */
@Component
public class FormatHandlerRegistry {

    private final Map<BookFormat, FormatHandler> handlers = new EnumMap<>(BookFormat.class);

    /**
     * Creates the registry from all auto-collected handler beans (highest priority
     * wins when several handlers declare the same format).
     *
     * @param handlerBeans all {@link FormatHandler} beans, may be empty
     */
    public FormatHandlerRegistry(List<FormatHandler> handlerBeans) {
        handlerBeans.stream()
                .sorted(java.util.Comparator.comparingInt(FormatHandler::order).reversed())
                .forEach(handler -> handlers.putIfAbsent(handler.format(), handler));
    }

    /**
     * Looks up the handler for a format.
     *
     * @param format book format
     * @return matching handler or null when no handler is registered yet
     */
    public FormatHandler get(BookFormat format) {
        return handlers.get(format);
    }
}
