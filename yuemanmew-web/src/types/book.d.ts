/** 书籍领域类型占位（阶段0 只定义类型，不含任何业务实现）。 */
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
  }
}
