package com.yuemanmew.module.reader;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuemanmew.infrastructure.event.InMemoryEventPublisher;
import com.yuemanmew.infrastructure.event.EventPublisher;
import com.yuemanmew.support.BookFixtures;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Content distribution contract (Docs/08 §3.3-⑥, §8-1): full 200 streams, single-segment
 * Range → 206 + Content-Range, invalid/unsatisfiable → 416 + code=1001, unknown uuid →
 * real HTTP 404 + code=2001. Runs against the temporary mysqld (3307).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "ym.integration.enabled", matches = "true")
class ContentRangeIntegrationTest {

    private static Path storageDir;

    @TestConfiguration
    static class InMemoryEventPublisherConfig {

        @Bean
        @Primary
        EventPublisher inMemoryEventPublisher() {
            return new InMemoryEventPublisher();
        }
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws IOException {
        storageDir = Files.createTempDirectory("yuemanmew-content-it-storage");
        registry.add("yue.file.root-path", () -> storageDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanEnvironment() throws IOException {
        jdbcTemplate.update("DELETE FROM t_book");
        eventPublisher.clear();
        try (Stream<Path> files = Files.list(storageDir)) {
            files.forEach(path -> path.toFile().delete());
        }
    }

    private String upload(String fileName, byte[] content) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/books")
                        .file(new MockMultipartFile("file", fileName, null, content)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return body.get("data").get("uuid").asText();
    }

    @Test
    void fullContentReturns200WithExactBytesAndHeaders() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);

        MvcResult result = mockMvc.perform(get("/api/v1/content/" + uuid))
                .andExpect(status().isOk())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(header().string("Content-Type", "application/epub+zip"))
                .andReturn();

        assertArrayEquals(epub, result.getResponse().getContentAsByteArray(), "全量响应必须逐字节一致");
    }

    @Test
    void singleSegmentRangeReturns206WithExactly1024Bytes() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);

        MvcResult ranged = mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=0-1023"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(header().string("Content-Range", "bytes 0-1023/" + epub.length))
                .andReturn();

        byte[] body = ranged.getResponse().getContentAsByteArray();
        assertEquals(1024, body.length, "单段 Range 必须恰好返回 1024 字节");
        byte[] expected = new byte[1024];
        System.arraycopy(epub, 0, expected, 0, 1024);
        assertArrayEquals(expected, body);
    }

    @Test
    void openEndedRangeReturnsToEofAndSuffixRangeReturnsTail() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);

        MvcResult openEnded = mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=" + (epub.length - 10) + "-"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes " + (epub.length - 10) + "-" + (epub.length - 1) + "/" + epub.length))
                .andReturn();
        byte[] tail = new byte[10];
        System.arraycopy(epub, epub.length - 10, tail, 0, 10);
        assertArrayEquals(tail, openEnded.getResponse().getContentAsByteArray());

        MvcResult suffix = mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=-20"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes " + (epub.length - 20) + "-" + (epub.length - 1) + "/" + epub.length))
                .andReturn();
        assertEquals(20, suffix.getResponse().getContentAsByteArray().length);
    }

    @Test
    void endBeyondFileSizeIsClampedToTotalMinusOne() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);

        MvcResult result = mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=100-99999999"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 100-" + (epub.length - 1) + "/" + epub.length))
                .andReturn();
        assertEquals(epub.length - 100, result.getResponse().getContentAsByteArray().length);
    }

    @Test
    void multiSegmentRangeIsRejected416WithCode1001() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);
        // B-4（Docs/08 §3.3-⑤/§7-6）：416 必须携带 Content-Range: bytes */{total} 告知总长
        mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=0-1,5-9"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(header().string("Content-Range", "bytes */" + epub.length))
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void reversedRangeIsRejected416WithCode1001() throws Exception {
        String uuid = upload("valid.epub", BookFixtures.validEpub());
        mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=5-2"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(header().string("Content-Range", "bytes */" + BookFixtures.validEpub().length));
    }

    @Test
    void startBeyondFileSizeIsRejected416WithCode1001() throws Exception {
        byte[] epub = BookFixtures.validEpub();
        String uuid = upload("valid.epub", epub);
        mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=" + epub.length + "-"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(header().string("Content-Range", "bytes */" + epub.length));
    }

    @Test
    void unknownUuidReturnsRealHttp404WithCode2001() throws Exception {
        mockMvc.perform(get("/api/v1/content/definitely-not-exists"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("书籍不存在"))
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void transcodedTxtIsServedAsUtf8PlainText() throws Exception {
        String uuid = upload("gbk.txt", BookFixtures.gbkChapterText());

        MvcResult result = mockMvc.perform(get("/api/v1/content/" + uuid))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/plain;charset=UTF-8"))
                .andReturn();
        String served = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertEquals(BookFixtures.gbkChapterString(), served, "阅读端必须读到 UTF-8 转码后内容");
    }

    @Test
    void uploadedTxtMetadataReflectsDetectionAndChapters() throws Exception {
        String uuid = upload("gbk.txt", BookFixtures.gbkChapterText());
        mockMvc.perform(get("/api/v1/books/" + uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.encoding").value("GB18030"))
                .andExpect(jsonPath("$.data.pageCount").value(3));
    }

    @Test
    void uploadedEpubMetadataMatchesOpf() throws Exception {
        String uuid = upload("valid.epub", BookFixtures.validEpub());
        mockMvc.perform(get("/api/v1/books/" + uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("测试电子书"))
                .andExpect(jsonPath("$.data.author").value("张三"))
                .andExpect(jsonPath("$.data.pageCount").value(3));
    }

    @Test
    void uploadedPdfPageCountMatchesFixture() throws Exception {
        String uuid = upload("sample.pdf", BookFixtures.pdfBytes(3));
        mockMvc.perform(get("/api/v1/books/" + uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.pageCount").value(3));
    }

    @Test
    void bigFileFirstScreenRangeSmoke() throws Exception {
        // T1.5-④ 大文件首屏：构造 64 页 PDF（约 8KB），验证首段 1024 字节可达；
        // 完整 500MB 级首屏耗时口径由 QA 实测（Docs/07 T1.5-④），此处为冒烟级。
        String uuid = upload("big.pdf", BookFixtures.pdfBytes(64));
        MvcResult result = mockMvc.perform(get("/api/v1/content/" + uuid).header("Range", "bytes=0-1023"))
                .andExpect(status().isPartialContent())
                .andReturn();
        assertEquals(1024, result.getResponse().getContentAsByteArray().length);
    }
}
