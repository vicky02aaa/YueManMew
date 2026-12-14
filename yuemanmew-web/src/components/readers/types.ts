/**
 * 阅读器渲染器扩展点（阶段0 仅类型定义，阶段1 起注册具体实现）。
 * 契约对齐框架文档 §10.2：format / match / render / destroy。
 */

/** 渲染器上下文：由阅读器容器在挂载时构造。 */
export interface ReaderContext {
  bookId: string;
  uuid: string;
  format: BookFormat;
  container: HTMLElement;
}

/** 渲染器统一接口；新增格式只需新增实现并注册，不改容器代码。 */
export interface ReaderRenderer {
  readonly format: BookFormat;
  match(ctx: ReaderContext): boolean;
  render(container: HTMLElement, ctx: ReaderContext): void;
  destroy(): void;
}
