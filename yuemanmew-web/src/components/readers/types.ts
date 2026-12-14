/**
 * 阅读器渲染器扩展点（阶段1 起注册具体实现）。
 * 契约对齐框架文档 §10.2：format / match / render / destroy，
 * 并按 §7 共享约定预留 goto / getToc 与进度、目录回调。
 */

/** 渲染器进度载荷：position 为 0-100 整数百分比，cfi/page 为格式扩展定位。 */
export interface ReaderProgressPayload {
  position: number;
  cfi?: string;
  page?: number;
}

/** 目录条目：target 为格式自定义定位串（EPUB CFI、PDF 页码、TXT 行号）。 */
export interface ReaderTocItem {
  title: string;
  target: string;
}

/** 书籍元信息：由容器从 BookVO 归一化后注入，渲染器只读不回写。 */
export interface ReaderBookMeta {
  title: string | null;
  author: string | null;
  encoding: string | null;
  pageCount: number | null;
}

/** 初始进度快照：容器从 reader store 读取后注入（持久化属于 U4）。 */
export interface ReaderProgressSnapshot {
  uuid: string;
  position: number;
  updatedAt: string;
  cfi?: string;
}

/**
 * 渲染器与容器之间的桥：由容器创建并传入，渲染器挂载后填充实现。
 * 未渲染时调用需安全降级（容器侧已在适配器层兜底）。
 */
export interface ReaderBridge {
  goto?: (target: string) => void;
  getToc?: () => ReaderTocItem[];
}

/** 渲染器上下文：由阅读器容器在挂载时构造。 */
export interface ReaderContext {
  bookId: string;
  uuid: string;
  format: BookFormat;
  container: HTMLElement;
  book?: ReaderBookMeta;
  /** 进度回传回调（容器负责展示与后续持久化）。 */
  onProgress?: (progress: ReaderProgressPayload) => void;
  /** 目录回传回调：目录异步就绪后由渲染器调用。 */
  onToc?: (items: ReaderTocItem[]) => void;
  /** 初始进度快照；存在时渲染器应恢复定位。 */
  initialProgress?: ReaderProgressSnapshot;
}

/** 渲染器统一接口；新增格式只需新增实现并注册，不改容器代码。 */
export interface ReaderRenderer {
  readonly format: BookFormat;
  match(ctx: ReaderContext): boolean;
  render(container: HTMLElement, ctx: ReaderContext): void;
  destroy(): void;
  /** 跳转到 target（格式自定义定位串）；未渲染时安全降级。 */
  goto?(target: string): void;
  /** 返回目录；无目录或未渲染时返回空数组。 */
  getToc?(): ReaderTocItem[];
}
