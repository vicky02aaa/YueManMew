package com.yuemanmew.module.book;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuemanmew.common.trace.TraceIdFilter;
import com.yuemanmew.infrastructure.event.InMemoryEventPublisher;
import com.yuemanmew.infrastructure.event.EventPublisher;
import com.yuemanmew.support.BookFixtures;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full upload-chain integration test against a temporary mysqld (3307).
 *
 * <p>Enabled with {@code -Dym.integration.enabled=true} once the temporary instance is
 * running (see {@code scripts/run-it.sh}). RabbitMQ is absent in this environment, so the
 * {@code EventPublisher} is replaced by an in-memory capturing implementation (Docs/08 §5.2).</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "ym.integration.enabled", matches = "true")
class BookApiControllerIntegrationTest {

    /** Heavy zip thresholds are scaled down so no 500MB fixture is materialized (Docs/08 §5.2). */
    private static final long SCALED_SUSPICIOUS_MIN_BYTES = 100L * 1024L;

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
    static void registerScaledProperties(DynamicPropertyRegistry registry) throws IOException {
        storageDir = Files.createTempDirectory("yuemanmew-it-storage");
        registry.add("yue.file.root-path", () -> storageDir.toString());
        registry.add("spring.servlet.multipart.max-file-size", () -> "2MB");
        registry.add("spring.servlet.multipart.max-request-size", () -> "3MB");
        registry.add("yue.file.max-upload-mb", () -> "2");
        registry.add("yue.file.zip-suspicious-min-bytes", () -> String.valueOf(SCALED_SUSPICIOUS_MIN_BYTES));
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

    @Test
    void uploadValidEpubPdfTxtAllReturnBookVo() throws Exception {
        JsonNode epub = upload("valid.epub", BookFixtures.validEpub());
        assertEquals(0, epub.get("code").asInt());
        JsonNode epubVo = epub.get("data");
        assertEquals(36, epubVo.get("uuid").asText().length());
        assertEquals("EPUB", epubVo.get("format").asText());
        assertTrue(epubVo.get("fileSize").asLong() > 0);
        assertNotNull(epubVo.get("createdAt").asText());
        assertEquals("测试电子书", epubVo.get("title").asText(), "EPUB 处理器回填 OPF dc:title");
        assertEquals("张三", epubVo.get("author").asText());
        assertEquals(3, epubVo.get("pageCount").asInt(), "spine 章节数");

        JsonNode pdf = upload("sample.pdf", BookFixtures.pdfBytes(3));
        assertEquals(0, pdf.get("code").asInt());
        assertEquals("PDF", pdf.get("data").get("format").asText());
        assertEquals(3, pdf.get("data").get("pageCount").asInt(), "/Type /Page 计数");

        JsonNode txt = upload("utf8.txt", BookFixtures.utf8Text());
        assertEquals(0, txt.get("code").asInt());
        assertEquals("TXT", txt.get("data").get("format").asText());
        assertEquals("UTF-8", txt.get("data").get("encoding").asText(), "编码探测记录");
        assertTrue(txt.get("data").get("pageCount").isNull(), "无第X章标记时章节数为 null");

        assertEquals(3, storedFileCount(), "三个合法文件均落盘");
    }

    @Test
    void explicitTitleOverridesFallback() throws Exception {
        mockMvc.perform(multipart("/api/v1/books")
                        .file(new MockMultipartFile("file", "valid.epub", null, BookFixtures.validEpub()))
                        .param("title", "我的手动书名"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("我的手动书名"));
    }

    @Test
    void bookVoExposesWhitelistFieldsOnly() throws Exception {
        JsonNode response = upload("valid.epub", BookFixtures.validEpub());
        JsonNode vo = response.get("data");
        Set<String> fieldNames = Set.of("id", "uuid", "title", "author", "format", "fileSize",
                "encoding", "pageCount", "createdAt");
        assertEquals(fieldNames, iterableToSet(vo.fieldNames()));
        assertTrue(vo.get("id").isTextual(), "id 必须字符串化");
    }

    @Test
    void exeRenamedEpubRejected1002WithoutResidue() throws Exception {
        JsonNode response = upload("fake.epub", BookFixtures.fakeEpub());
        assertEquals(1002, response.get("code").asInt());
        assertEquals(0, storedFileCount(), "伪装文件不得落盘");
    }

    @Test
    void exeSuffixRejected1002ByEntryValidation() throws Exception {
        JsonNode response = upload("malware.exe", BookFixtures.exeBytes());
        assertEquals(1002, response.get("code").asInt(), response.toString());
        assertEquals(0, storedFileCount());
    }

    @Test
    void oversizeFileRejected1003() throws Exception {
        byte[] oversized = new byte[3 * 1024 * 1024];
        JsonNode response = upload("big.txt", oversized);
        assertEquals(1003, response.get("code").asInt(), response.toString());
        assertEquals(0, storedFileCount());
    }

    @Test
    void zipBombRejected1004WithoutResidue() throws Exception {
        JsonNode response = upload("bomb.epub", BookFixtures.bombEpub(600L * 1024L));
        assertEquals(1004, response.get("code").asInt());
        assertEquals(0, storedFileCount(), "zip 炸弹零落盘");
    }

    @Test
    void traversalEntryRejected1004WithoutResidue() throws Exception {
        JsonNode response = upload("traversal.epub", BookFixtures.traversalEpub());
        assertEquals(1004, response.get("code").asInt());
        assertEquals(0, storedFileCount());
    }

    @Test
    void deepNestedZipRejected1004() throws Exception {
        JsonNode response = upload("nested.epub", BookFixtures.deepNestedEpub());
        assertEquals(1004, response.get("code").asInt());
        assertEquals(0, storedFileCount());
    }

    @Test
    void paginationReturnsTotalAndFormatFilterWorks() throws Exception {
        upload("book-one.epub", BookFixtures.validEpub());
        upload("book-two.pdf", BookFixtures.pdfBytes(3));
        mockMvc.perform(multipart("/api/v1/books")
                        .file(new MockMultipartFile("file", "book-three.epub", null, BookFixtures.validEpub()))
                        .param("title", "关键词之书"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/books").param("pageNum", "1").param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.list.length()").value(2))
                .andExpect(jsonPath("$.data.pageNum").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(2));

        mockMvc.perform(get("/api/v1/books").param("format", "PDF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].format").value("PDF"));

        mockMvc.perform(get("/api/v1/books").param("keyword", "关键词"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(get("/api/v1/books").param("format", "DOC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1001));

        mockMvc.perform(get("/api/v1/books").param("pageSize", "51"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    void deleteThenDetailReturns2001() throws Exception {
        JsonNode response = upload("valid.epub", BookFixtures.validEpub());
        String id = response.get("data").get("id").asText();
        String uuid = response.get("data").get("uuid").asText();

        mockMvc.perform(delete("/api/v1/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/books/" + uuid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("书籍不存在"));

        mockMvc.perform(delete("/api/v1/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        assertEquals(1, eventPublisher.getPublished().stream()
                .filter(event -> "book.deleted".equals(event.routingKey()))
                .count(), "删除发布 book.deleted 事件（Docs/08 §8-9）");
    }

    @Test
    void uploadedEventContractIsComplete() throws Exception {
        mockMvc.perform(multipart("/api/v1/books")
                        .file(new MockMultipartFile("file", "valid.epub", null, BookFixtures.validEpub()))
                        .header(TraceIdFilter.HEADER_NAME, "0123456789abcdef0123456789abcdef"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        List<InMemoryEventPublisher.PublishedEvent> events = eventPublisher.getPublished();
        assertEquals(1, events.size());
        InMemoryEventPublisher.PublishedEvent recorded = events.get(0);
        assertEquals("book.uploaded", recorded.routingKey());

        com.yuemanmew.infrastructure.event.DomainEvent event = recorded.event();
        assertEquals("BookUploadedEvent", event.getType());
        assertEquals(36, event.getEventId().length());
        assertEquals("0123456789abcdef0123456789abcdef", event.getTraceId());
        assertNotNull(event.getOccurredAt());
        assertInstanceOfInstant(event.getOccurredAt());

        String json = objectMapper.writeValueAsString(event);
        JsonNode body = objectMapper.readTree(json);
        assertEquals("BookUploadedEvent", body.get("type").asText());
        assertEquals("EPUB", body.get("format").asText(), "事件体 format 必须为字符串（Docs/08 §3.4）");
        assertNotNull(body.get("bookUuid").asText());
        assertTrue(body.get("occurredAt").asText().endsWith("Z"), "occurredAt 必须为 ISO-8601 UTC");
    }

    private static void assertInstanceOfInstant(Object value) {
        assertTrue(value instanceof Instant, "occurredAt 必须为 Instant（UTC）");
    }

    private JsonNode upload(String fileName, byte[] content) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/books")
                        .file(new MockMultipartFile("file", fileName, null, content)))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private int storedFileCount() throws IOException {
        try (Stream<Path> files = Files.list(storageDir)) {
            return (int) files.count();
        }
    }

    private Set<String> iterableToSet(java.util.Iterator<String> iterator) {
        Set<String> names = new java.util.HashSet<>();
        iterator.forEachRemaining(names::add);
        return names;
    }
}
