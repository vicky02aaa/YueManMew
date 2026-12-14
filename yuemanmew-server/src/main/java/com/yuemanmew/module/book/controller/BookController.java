package com.yuemanmew.module.book.controller;

import com.yuemanmew.common.result.PageResult;
import com.yuemanmew.common.result.Result;
import com.yuemanmew.module.book.dto.BookUploadDTO;
import com.yuemanmew.module.book.query.BookQuery;
import com.yuemanmew.module.book.service.BookService;
import com.yuemanmew.module.book.vo.BookVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Book shelf endpoints: upload, paged list, uuid detail and logical delete.
 * All responses keep HTTP 200 with a unified {@link Result} body (phase 0 convention;
 * only {@code /content/**} deviates in later units).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/books")
public class BookController {

    private final BookService bookService;

    /**
     * Creates the controller.
     *
     * @param bookService book shelf service
     */
    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /**
     * Uploads a book (multipart/form-data).
     *
     * @param dto upload payload
     * @return created book view object
     */
    @PostMapping
    public Result<BookVO> upload(@Valid BookUploadDTO dto) {
        return Result.ok(bookService.upload(dto));
    }

    /**
     * Paged book list with keyword/format filters.
     *
     * @param query query parameters
     * @return paged book view objects
     */
    @GetMapping
    public Result<PageResult<BookVO>> list(@Valid BookQuery query) {
        return Result.ok(bookService.list(query));
    }

    /**
     * Fetches a book by its business uuid.
     *
     * @param uuid business uuid
     * @return book view object
     */
    @GetMapping("/{uuid}")
    public Result<BookVO> getByUuid(@PathVariable String uuid) {
        return Result.ok(bookService.getByUuid(uuid));
    }

    /**
     * Logically deletes a book by numeric id.
     *
     * @param id numeric primary key
     * @return empty success result
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        bookService.delete(id);
        return Result.<Void>ok(null);
    }
}
