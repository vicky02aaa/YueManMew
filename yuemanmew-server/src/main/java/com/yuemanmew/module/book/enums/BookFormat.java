package com.yuemanmew.module.book.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/** Book formats persisted as TINYINT, never as database ENUM. */
public enum BookFormat {
    EPUB(1),
    PDF(2),
    TXT(3),
    CBZ(4),
    CBR(5),
    MOBI(6),
    AZW3(7);

    @EnumValue
    @JsonValue
    private final int value;

    BookFormat(int value) {
        this.value = value;
    }

    /**
     * Resolves a format from its stored numeric value.
     *
     * @param value TINYINT value
     * @return matching format, or null when unknown
     */
    public static BookFormat fromValue(int value) {
        return Arrays.stream(values())
                .filter(format -> format.value == value)
                .findFirst()
                .orElse(null);
    }

    public int getValue() {
        return value;
    }
}
