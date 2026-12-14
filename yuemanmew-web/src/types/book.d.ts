/** 书籍领域类型（阶段1 起对齐后端 BookVO 全量出参）。 */
export {};

declare global {
  /** 与后端 BookFormat 枚举一一对应的字符串格式标识。 */
  type BookFormat = 'EPUB' | 'PDF' | 'TXT' | 'CBZ' | 'CBR' | 'MOBI' | 'AZW3';

  /** 与后端 BookVO 出参对齐的前端视图对象。Long 型 ID 以字符串承载避免精度丢失。 */
  interface BookVO {
    id: string;
    uuid: string;
    title: string | null;
    author: string | null;
    format: BookFormat;
    fileSize: number;
    /** 后端解析出的原文件编码（TXT 专属，其余为 null）。 */
    encoding?: string | null;
    /** 页数语义（§8-3）：PDF=页数、EPUB=spine 数、TXT=章节数（可为 null）。 */
    pageCount?: number | null;
    createdAt?: string;
    updatedAt?: string;
  }
}
