/**
 * 阅读器渲染器扩展点（阶段1 起注册具体实现）。
 * 契约对齐框架文档 §10.2：format / match / render / destroy，
 * 并按 §7 共享约定预留 goto / getToc 与进度、目录回调。
 */

/** 渲染器进度载荷（§7-8 语义：展示用百分比 + 格式专属定位字段）。 */
export interface ReaderProgressPayload {
  /** 展示用 0-100 整数百分比（工具栏显示）。 */
  position: number;
  /** EPUB 精确恢复定位（epubcfi）。 */
  cfi?: string;
  /** PDF 当前页码（1 起）。 */
  page?: number;
  /** EPUB spine 章节序号（0 起）。 */
  spineIndex?: number;
  /** TXT 滚动位置万分比（0-10000 整数）。 */
  permyriad?: number;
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

/** 初始进度快照：容器从 reader store 读取后注入（持久化属于 U4，已在 U4 闭环）。 */
export interface ReaderProgressSnapshot {
  uuid: string;
  /** §7-8 语义：EPUB=spine 序号（0 起）；PDF=页码（1 起）；TXT=滚动万分比（0-10000）。 */
  position: number;
  updatedAt: string;
  cfi?: string;
  format?: BookFormat;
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
