import type { PageResult } from '../types';
import { request } from '../request';

/**
 * 书籍 API 类型化封装（阶段1 先补详情接口；上传/列表/删除属于 U4）。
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

/** 按 uuid 查询书籍详情（阅读器容器入口依赖）。 */
export function getBook(uuid: string): Promise<BookDetailResult> {
  return request.get<BookDetailResult>(BOOK_ENDPOINTS.detail(uuid));
}
