package com.yuemanmew.module.book;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuemanmew.module.book.entity.Book;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.book.mapper.BookMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Database integration test. Enabled with {@code -Dym.integration.enabled=true} once
 * the Compose dependencies and the test schema are available.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
@EnabledIfSystemProperty(named = "ym.integration.enabled", matches = "true")
class BookMapperIntegrationTest {

    @Autowired
    private BookMapper bookMapper;

    @Test
    void insertAndSelectByUuidFillUtcTimestamps() {
        String uuid = UUID.randomUUID().toString();
        Book book = newBook(uuid);
        assertEquals(1, bookMapper.insert(book));

        Book loaded = bookMapper.selectByUuid(uuid);
        assertNotNull(loaded);
        assertEquals(BookFormat.EPUB, loaded.getFormat());
        assertEquals("测试书籍", loaded.getTitle());
        assertNotNull(loaded.getCreatedAt());
        assertNotNull(loaded.getUpdatedAt());
        assertFalse(loaded.getDeleted());
        assertTrue(Duration.between(loaded.getCreatedAt(), LocalDateTime.now(ZoneOffset.UTC)).abs()
                .compareTo(Duration.ofSeconds(5)) < 0);
    }

    @Test
    void logicalDeleteHidesBookFromSelectByUuid() {
        String uuid = UUID.randomUUID().toString();
        Book book = newBook(uuid);
        bookMapper.insert(book);

        assertEquals(1, bookMapper.deleteById(book.getId()));
        assertNull(bookMapper.selectByUuid(uuid));
    }

    @Test
    void paginationReturnsTotalAndPageRows() {
        for (int index = 0; index < 3; index++) {
            bookMapper.insert(newBook(UUID.randomUUID().toString()));
        }

        IPage<Book> page = bookMapper.selectPage(new Page<>(1, 2),
                Wrappers.<Book>lambdaQuery().orderByAsc(Book::getUuid));
        assertEquals(3L, page.getTotal());
        assertEquals(2, page.getRecords().size());
        assertEquals(1, page.getCurrent());
        assertEquals(2, page.getSize());
    }

    private Book newBook(String uuid) {
        Book book = new Book();
        book.setUuid(uuid);
        book.setTitle("测试书籍");
        book.setAuthor("测试作者");
        book.setFormat(BookFormat.EPUB);
        book.setStoragePath("books/" + uuid + ".epub");
        book.setFileSize(1024L);
        book.setEncoding("UTF-8");
        book.setPageCount(10);
        book.setTraceId(UUID.randomUUID().toString().replace("-", ""));
        return book;
    }
}
