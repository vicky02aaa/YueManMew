package com.yuemanmew.module.book.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yuemanmew.module.book.entity.Book;
import org.apache.ibatis.annotations.Param;

/** Book persistence mapper. */
public interface BookMapper extends BaseMapper<Book> {

    /**
     * Finds an undeleted book by its business uuid.
     *
     * @param uuid business uuid
     * @return matching book or null
     */
    Book selectByUuid(@Param("uuid") String uuid);
}
