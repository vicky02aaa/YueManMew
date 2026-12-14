package com.yuemanmew.module.book.service;

import com.yuemanmew.common.result.PageResult;
import com.yuemanmew.module.book.dto.BookUploadDTO;
import com.yuemanmew.module.book.query.BookQuery;
import com.yuemanmew.module.book.vo.BookVO;

/** Book shelf service: upload, paged list, detail by uuid and logical delete. */
public interface BookService {

    /**
     * Uploads a book: validates magic bytes and zip safety, stores the file,
     * persists the entity and publishes the {@code book.uploaded} event.
     *
     * @param dto upload payload
     * @return created book view object
     */
    BookVO upload(BookUploadDTO dto);

    /**
     * Paged book list with keyword and format filters.
     *
     * @param query query parameters
     * @return paged view objects
     */
    PageResult<BookVO> list(BookQuery query);

    /**
     * Fetches a single book by its business uuid.
     *
     * @param uuid business uuid
     * @return book view object
     */
    BookVO getByUuid(String uuid);

    /**
     * Logically deletes a book by its numeric primary key and publishes the
     * {@code book.deleted} event.
     *
     * @param id numeric primary key
     */
    void delete(Long id);
}
