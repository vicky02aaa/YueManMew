package com.yuemanmew.common.result;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Pagination payload. Always carried inside {@code Result.data}, never as a Result subclass.
 *
 * @param <T> row type
 */
@JsonPropertyOrder({"list", "total", "pageNum", "pageSize"})
public class PageResult<T> {

    private final List<T> list;
    private final long total;
    private final int pageNum;
    private final int pageSize;

    private PageResult(List<T> list, long total, int pageNum, int pageSize) {
        this.list = list;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    /**
     * Creates a pagination payload.
     *
     * @param list     page rows
     * @param total    total row count
     * @param pageNum  current page number
     * @param pageSize page size
     * @param <T>      row type
     * @return pagination payload
     */
    public static <T> PageResult<T> of(List<T> list, long total, int pageNum, int pageSize) {
        return new PageResult<>(list, total, pageNum, pageSize);
    }

    public List<T> getList() {
        return list;
    }

    public long getTotal() {
        return total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }
}
