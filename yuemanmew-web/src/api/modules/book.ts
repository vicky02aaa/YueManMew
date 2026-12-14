import type { PageResult } from '../types';

/**
 * 书籍 API 类型化占位（阶段0 仅路径与类型，不发出任何请求；阶段1 填充实现）。
 */

export const BOOK_ENDPOINTS = {
  upload: '/books',
  list: '/books',
  detail: (uuid: string): string => `/books/${encodeURIComponent(uuid)}`,
  remove: (id: string): string => `/books/${encodeURIComponent(id)}`,
} as const;

/** 书籍列表查询条件。 */
export interface BookListQuery extends YmPageQuery {
  keyword?: string;
  format?: BookFormat;
}

/** 上传请求参数（阶段1 使用 FormData 承载文件）。 */
export interface BookUploadPayload {
  title?: string;
  file: File;
}

/** 列表接口载荷。 */
export type BookListResult = PageResult<BookVO>;

/** 详情接口载荷。 */
export type BookDetailResult = BookVO;
