package com.yuemanmew.module.book.dto;

import com.yuemanmew.common.validation.annotations.ValidBookFile;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/** Upload request payload: the book file plus an optional custom title. */
@Data
public class BookUploadDTO {

    /** Book file; entry-level pre-check only (deep magic-bytes stay in the service). */
    @ValidBookFile
    private MultipartFile file;

    /** Optional custom title, max 255 chars (DB column width). */
    @Size(max = 255, message = "书名长度不能超过255个字符")
    private String title;
}
