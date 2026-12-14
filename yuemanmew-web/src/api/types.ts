/**
 * 前后端契约镜像类型：逐字段对齐后端 Result<T> / PageResult<T>。
 * 阶段0 约定：所有业务响应 HTTP 状态恒为 200，成败由 code 表达。
 */

/** 后端统一响应体 Result<T> 的前端镜像。 */
export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
  traceId: string;
}

/** 后端分页载荷 PageResult<T>（与 Result 为组合关系，不继承）。 */
export interface PageResult<T> {
  list: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

/** 业务失败时由请求层抛出的异常载荷。 */
export interface ApiFailure {
  code: number;
  message: string;
  traceId: string;
}
