package com.yuemanmew.module.book.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/** Book list query parameters. Defaults: page 1, size 10; size capped at 50. */
@Data
public class BookQuery {

    /** Page number, starting at 1. */
    @Min(value = 1, message = "页码必须从1开始")
    private Integer pageNum = 1;

    /** Page size, 1-50. */
    @Min(value = 1, message = "每页条数至少为1")
    @Max(value = 50, message = "每页最多50条")
    private Integer pageSize = 10;

    /** Keyword matched against title/author. */
    private String keyword;

    /** Format filter, case-insensitive format name. */
    private String format;
}
