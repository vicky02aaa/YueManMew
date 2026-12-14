package com.yuemanmew.module.metadata;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.module.metadata.entity.BookMetadata;
import com.yuemanmew.module.metadata.impl.EpubMetadataExtractor;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** EPUB metadata extraction contract: container.xml → OPF → title/author/spine/NCX chapters. */
class EpubMetadataExtractorTest {

    private final EpubMetadataExtractor extractor = new EpubMetadataExtractor();

    @Test
    void extractsTitleAuthorAndCountsFromValidEpub() {
        BookMetadata metadata = extractor.extract(new ByteArrayInputStream(BookFixtures.validEpub()));
        assertEquals("测试电子书", metadata.getTitle());
        assertEquals("张三", metadata.getAuthor());
        assertEquals(3, metadata.getSpineCount());
        assertEquals(3, metadata.getChapterCount());
    }

    @Test
    void missingContainerXmlIsRejectedAsFileTypeInvalid() {
        byte[] noContainer = BookFixtures.epubOf(java.util.Map.of("OEBPS/content.opf", "<package/>".getBytes()));
        assertThrows(BizException.class, () -> extractor.extract(new ByteArrayInputStream(noContainer)));
    }

    @Test
    void missingOpfIsRejectedAsFileTypeInvalid() {
        byte[] noOpf = BookFixtures.epubOf(java.util.Map.of("META-INF/container.xml",
                containerXmlTo("OEBPS/missing.opf").getBytes()));
        assertThrows(BizException.class, () -> extractor.extract(new ByteArrayInputStream(noOpf)));
    }

    @Test
    void plainZipWithoutEpubStructureIsRejected() {
        byte[] zip = BookFixtures.zipOf(java.util.Map.of("random.txt", "not an epub".getBytes()));
        assertThrows(BizException.class, () -> extractor.extract(new ByteArrayInputStream(zip)));
    }

    @Test
    void emptyStreamIsRejected() {
        assertThrows(BizException.class, () -> extractor.extract(InputStream.nullInputStream()));
    }

    private String containerXmlTo(String opfPath) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">\n"
                + "  <rootfiles><rootfile full-path=\"" + opfPath
                + "\" media-type=\"application/oebps-package+xml\"/></rootfiles>\n"
                + "</container>\n";
    }
}
