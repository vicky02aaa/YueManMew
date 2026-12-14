CREATE TABLE IF NOT EXISTS `t_book` (
  `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `uuid`         VARCHAR(36)     NOT NULL COMMENT '业务唯一标识(UUID)',
  `title`        VARCHAR(255)    DEFAULT NULL COMMENT '书名',
  `author`       VARCHAR(255)    DEFAULT NULL COMMENT '作者',
  `format`       TINYINT         NOT NULL COMMENT '格式:1=EPUB,2=PDF,3=TXT,4=CBZ,5=CBR,6=MOBI,7=AZW3',
  `storage_path` VARCHAR(512)    DEFAULT NULL COMMENT '存储相对路径(阶段1写入)',
  `file_size`    BIGINT          DEFAULT NULL COMMENT '文件字节数',
  `encoding`     VARCHAR(32)     DEFAULT NULL COMMENT 'TXT编码探测结果',
  `page_count`   INT             DEFAULT NULL COMMENT '页数/章节数',
  `trace_id`     VARCHAR(64)     DEFAULT NULL COMMENT '上传链路标识',
  `created_at`   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间(UTC)',
  `updated_at`   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间(UTC)',
  `deleted`      TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0=正常,1=删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_book_uuid` (`uuid`),
  KEY `idx_t_book_deleted` (`deleted`),
  KEY `idx_t_book_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书籍主表';
