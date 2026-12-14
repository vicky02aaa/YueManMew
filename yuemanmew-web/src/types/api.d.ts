/**
 * 全局 API 辅助类型。
 * 响应体与分页的规范定义在 src/api/types.ts（单一来源），此处仅声明供各层共用的查询约束。
 */
export {};

declare global {
  /** 分页查询参数的公共形状，与后端 PageResult 字段语义一致。 */
  interface YmPageQuery {
    pageNum: number;
    pageSize: number;
  }

  /** 任意响应载荷的约束：JSON 可序列化值。 */
  type YmApiPayload = Record<string, unknown> | readonly unknown[] | null;
}
