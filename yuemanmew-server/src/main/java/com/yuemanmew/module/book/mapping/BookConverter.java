package com.yuemanmew.module.book.mapping;

import com.yuemanmew.module.book.entity.Book;
import com.yuemanmew.module.book.vo.BookVO;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps {@link Book} entities to whitelisted {@link BookVO} payloads. Internal fields
 * (storagePath/traceId) are never carried over; the numeric id is stringified.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BookConverter {

    /**
     * Maps a single book entity to its view object.
     *
     * @param book entity
     * @return view object
     */
    @Mapping(target = "id", expression = "java(String.valueOf(book.getId()))")
    BookVO toVO(Book book);

    /**
     * Maps a list of book entities.
     *
     * @param books entities
     * @return view objects
     */
    List<BookVO> toVOList(List<Book> books);
}
