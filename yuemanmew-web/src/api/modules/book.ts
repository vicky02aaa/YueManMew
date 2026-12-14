import type { AxiosProgressEvent } from 'axios';
import type { ApiResponse, PageResult } from '../types';
import { http, request } from '../request';

/**
 * 书籍 API 类型化封装（F15：上传/列表/详情/删除）。
 * 上传使用 FormData + onUploadProgress；其余经 request 门面走 Result 解包。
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

/** 上传请求参数。 */
export interface BookUploadPayload {
  title?: string;
  file: File;
}

/** 列表接口载荷。 */
export type BookListResult = PageResult<BookVO>;

/** 详情接口载荷。 */
export type BookDetailResult = BookVO;

/** 上传进度回调（0-100 整数百分比）。 */
export type UploadProgressCallback = (percent: number) => void;

/** 按 uuid 查询书籍详情（阅读器容器入口依赖）。 */
export function getBook(uuid: string): Promise<BookDetailResult> {
  return request.get<BookDetailResult>(BOOK_ENDPOINTS.detail(uuid));
}

/** 分页查询书籍列表。 */
export function listBooks(query: BookListQuery): Promise<BookListResult> {
  return request.get<BookListResult>(BOOK_ENDPOINTS.list, { ...query });
}

/** 上传书籍：FormData 承载文件，进度经 onUploadProgress 回传 0-100。 */
export function uploadBook(
  payload: BookUploadPayload,
  onProgress?: UploadProgressCallback,
): Promise<BookVO> {
  const form: FormData = new FormData();
  if (payload.title !== undefined) {
    form.append('title', payload.title);
  }
  form.append('file', payload.file);
  return http.post<ApiResponse<BookVO>, BookVO>(BOOK_ENDPOINTS.upload, form, {
    onUploadProgress: (event: AxiosProgressEvent): void => {
      if (onProgress === undefined || !event.total) {
        return;
      }
      onProgress(Math.min(100, Math.round((event.loaded / event.total) * 100)));
    },
  }) as unknown as Promise<BookVO>;
}

/** 按 id 删除书籍（后端逻辑删除并发布 book.deleted 事件）。 */
export function removeBook(id: string): Promise<void> {
  return request.delete<void>(BOOK_ENDPOINTS.remove(id));
}
