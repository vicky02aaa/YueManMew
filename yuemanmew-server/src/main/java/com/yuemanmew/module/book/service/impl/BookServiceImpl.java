package com.yuemanmew.module.book.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuemanmew.common.config.RabbitMQConfig;
import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.PageResult;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.common.trace.TraceContext;
import com.yuemanmew.common.util.FileMagicUtil;
import com.yuemanmew.common.util.ZipSafetyUtil;
import com.yuemanmew.infrastructure.event.DomainEvent;
import com.yuemanmew.infrastructure.event.EventPublisher;
import com.yuemanmew.infrastructure.event.events.BookDeletedEvent;
import com.yuemanmew.infrastructure.event.events.BookUploadedEvent;
import com.yuemanmew.infrastructure.storage.FileStorage;
import com.yuemanmew.infrastructure.storage.StoredFile;
import com.yuemanmew.module.book.dto.BookUploadDTO;
import com.yuemanmew.module.book.entity.Book;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.book.mapper.BookMapper;
import com.yuemanmew.module.book.mapping.BookConverter;
import com.yuemanmew.module.book.query.BookQuery;
import com.yuemanmew.module.book.service.BookService;
import com.yuemanmew.module.book.vo.BookVO;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatHandler;
import com.yuemanmew.module.format.FormatHandlerRegistry;
import com.yuemanmew.module.format.FormatResult;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Book shelf service implementation. Upload order is fixed: suffix/size (entry
 * validation) → magic bytes → zip safety → format handling → disk write → DB insert
 * → event publish. Any failure before the disk write leaves zero residue (T1.1-④).
 */
@Slf4j
@Service
public class BookServiceImpl implements BookService {

    private static final String UNTITLED = "未命名书籍";

    private final BookMapper bookMapper;
    private final FileStorage fileStorage;
    private final FormatHandlerRegistry registry;
    private final EventPublisher eventPublisher;
    private final BookConverter converter;
    private final StorageProperties storageProperties;

    /**
     * Creates the service.
     *
     * @param bookMapper         book persistence
     * @param fileStorage        storage abstraction
     * @param registry           auto-collected format handlers
     * @param eventPublisher     domain event publisher
     * @param converter          entity-to-VO converter
     * @param storageProperties  upload limits
     */
    public BookServiceImpl(BookMapper bookMapper, FileStorage fileStorage, FormatHandlerRegistry registry,
                           EventPublisher eventPublisher, BookConverter converter,
                           StorageProperties storageProperties) {
        this.bookMapper = bookMapper;
        this.fileStorage = fileStorage;
        this.registry = registry;
        this.eventPublisher = eventPublisher;
        this.converter = converter;
        this.storageProperties = storageProperties;
    }

    @Override
    @Transactional
    public BookVO upload(BookUploadDTO dto) {
        MultipartFile file = dto.getFile();
        BookFormat format = detectFormat(file);
        if (format == BookFormat.EPUB) {
            ZipSafetyUtil.validate(inputStreamOf(file), storageProperties);
        }
        log.info("上传格式识别通过 format={} fileName={} traceId={}", format, file.getOriginalFilename(),
                TraceContext.getTraceId());

        FormatResult result = handleFormat(file, format);
        String title = resolveTitle(dto.getTitle(), result.getTitle(), file.getOriginalFilename());

        InputStream content = result.getTranscodedContent() != null
                ? result.getTranscodedContent()
                : inputStreamOf(file);
        StoredFile stored = fileStorage.save(content, file.getOriginalFilename());

        Book book = new Book();
        book.setUuid(stored.getUuid());
        book.setTitle(title);
        book.setAuthor(result.getAuthor());
        book.setFormat(format);
        book.setStoragePath(stored.getUuid());
        book.setFileSize(stored.getSize());
        book.setEncoding(result.getEncoding());
        book.setPageCount(result.getPageCount());
        book.setTraceId(TraceContext.getTraceId());
        bookMapper.insert(book);

        publishSafely(new BookUploadedEvent(book.getUuid(), book.getTitle(), format),
                RabbitMQConfig.ROUTING_KEY_BOOK_UPLOADED);
        log.info("书籍上架完成 uuid={} title={} format={} size={} traceId={}",
                book.getUuid(), title, format, stored.getSize(), TraceContext.getTraceId());
        return converter.toVO(book);
    }

    @Override
    public PageResult<BookVO> list(BookQuery query) {
        BookFormat format = parseFormat(query.getFormat());
        Page<Book> page = bookMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Book>lambdaQuery()
                        .and(query.getKeyword() != null && !query.getKeyword().isBlank(),
                                wrapper -> wrapper.like(Book::getTitle, query.getKeyword())
                                        .or()
                                        .like(Book::getAuthor, query.getKeyword()))
                        .eq(format != null, Book::getFormat, format)
                        .orderByDesc(Book::getCreatedAt));
        return PageResult.of(converter.toVOList(page.getRecords()), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public BookVO getByUuid(String uuid) {
        Book book = bookMapper.selectByUuid(uuid);
        if (book == null) {
            throw new BizException(ResultCode.BOOK_NOT_FOUND);
        }
        return converter.toVO(book);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Book book = bookMapper.selectById(id);
        if (book == null) {
            throw new BizException(ResultCode.BOOK_NOT_FOUND);
        }
        bookMapper.deleteById(id);
        fileStorage.delete(book.getStoragePath());
        publishSafely(new BookDeletedEvent(book.getUuid(), book.getTitle()),
                RabbitMQConfig.ROUTING_KEY_BOOK_DELETED);
        log.info("书籍逻辑删除完成 id={} uuid={}", id, book.getUuid());
    }

    private FormatResult handleFormat(MultipartFile file, BookFormat format) {
        FormatHandler handler = registry.get(format);
        if (handler == null) {
            // U1 ships without handlers; phase 2 registrations pick up automatically.
            return FormatResult.empty();
        }
        try (InputStream in = inputStreamOf(file)) {
            return handler.handle(new FormatContext(in, format, file.getOriginalFilename(), file.getSize()));
        } catch (IOException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private BookFormat detectFormat(MultipartFile file) {
        try {
            return FileMagicUtil.detect(file.getInputStream(), file.getOriginalFilename());
        } catch (IOException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private InputStream inputStreamOf(MultipartFile file) {
        try {
            return file.getInputStream();
        } catch (IOException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private String resolveTitle(String customTitle, String extractedTitle, String originalFileName) {
        if (customTitle != null && !customTitle.isBlank()) {
            return customTitle.trim();
        }
        if (extractedTitle != null && !extractedTitle.isBlank()) {
            return extractedTitle.trim();
        }
        if (originalFileName != null && originalFileName.lastIndexOf('.') > 0) {
            return originalFileName.substring(0, originalFileName.lastIndexOf('.'));
        }
        return UNTITLED;
    }

    private BookFormat parseFormat(String format) {
        if (format == null || format.isBlank()) {
            return null;
        }
        try {
            return BookFormat.valueOf(format.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID);
        }
    }

    private void publishSafely(DomainEvent event, String routingKey) {
        try {
            eventPublisher.publish(event, routingKey);
        } catch (RuntimeException exception) {
            log.warn("领域事件发布失败，降级为日志（不阻断业务）type={} routingKey={} reason={}",
                    event.getType(), routingKey, exception.getMessage());
        }
    }
}
