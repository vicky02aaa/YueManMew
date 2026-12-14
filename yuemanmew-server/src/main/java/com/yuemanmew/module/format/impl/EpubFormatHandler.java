package com.yuemanmew.module.format.impl;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatHandler;
import com.yuemanmew.module.format.FormatResult;
import com.yuemanmew.module.metadata.impl.EpubMetadataExtractor;
import com.yuemanmew.module.metadata.entity.BookMetadata;
import java.io.IOException;
import java.io.InputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * EPUB format handler: delegates metadata extraction (title/author/spine count,
 * per Docs/08 §8-3 page_count = spine 章节数) and keeps the original content as-is.
 */
@Slf4j
@Component
public class EpubFormatHandler implements FormatHandler {

    private final EpubMetadataExtractor metadataExtractor;

    /**
     * Creates the handler.
     *
     * @param metadataExtractor EPUB metadata extractor (concrete type: phase 1 ships exactly one)
     */
    public EpubFormatHandler(EpubMetadataExtractor metadataExtractor) {
        this.metadataExtractor = metadataExtractor;
    }

    @Override
    public BookFormat format() {
        return BookFormat.EPUB;
    }

    @Override
    public FormatResult handle(FormatContext context) {
        try (InputStream in = context.getContent()) {
            BookMetadata metadata = metadataExtractor.extract(in);
            return FormatResult.empty()
                    .withTitle(metadata.getTitle())
                    .withAuthor(metadata.getAuthor())
                    .withPageCount(metadata.getSpineCount());
        } catch (IOException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }
}
