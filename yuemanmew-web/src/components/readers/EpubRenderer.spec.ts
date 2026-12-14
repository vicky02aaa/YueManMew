import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import EpubRenderer from './EpubRenderer.vue';
import type { ReaderBridge, ReaderContext, ReaderTocItem } from './types';

const { epubMock, bookMock, renditionMock } = vi.hoisted(() => {
  const renditionMock = {
    display: vi.fn(async (): Promise<unknown> => undefined),
    on: vi.fn(),
    // B-8 复修：真实数据流中 percentage 依赖 locations.generate()（阶段 1 未启用），
    // mock 不含 percentage，才能反映「按 spine 序号估算」的真实计算路径
    currentLocation: vi.fn((): unknown => ({
      start: { index: 2, cfi: 'epubcfi(/6/4)' },
    })),
    destroy: vi.fn(),
  };
  const navItems: Array<{ label: string; href: string }> = [
    { label: ' 第一章 ', href: 'chapter1.xhtml' },
    { label: '第二章', href: 'chapter2.xhtml' },
  ];
  const bookMock = {
    renderTo: vi.fn((_element: HTMLElement): unknown => renditionMock),
    loaded: {
      navigation: Promise.resolve({
        forEach: (callback: (item: { label: string; href: string }) => void): void => {
          navItems.forEach(callback);
        },
      }),
    },
    // spine 总章节数供百分比估算（B-8）：5 章、恢复位 index=2 → (2+1)/5 = 60%
    spine: { items: [{}, {}, {}, {}, {}] },
    destroy: vi.fn(),
  };
  const epubMock = vi.fn((): unknown => bookMock);
  return { epubMock, bookMock, renditionMock };
});

vi.mock('epubjs', (): Record<string, unknown> => ({ default: epubMock }));

function makeCtx(overrides?: Partial<ReaderContext>): ReaderContext {
  return {
    bookId: '1',
    uuid: 'epub-uuid',
    format: 'EPUB',
    container: document.createElement('div'),
    book: { title: '测试电子书', author: '张三', encoding: null, pageCount: 3 },
    ...overrides,
  };
}

describe('EpubRenderer（epub.js 集成桥）', () => {
  beforeEach((): void => {
    renditionMock.display.mockClear();
    renditionMock.on.mockClear();
    renditionMock.currentLocation.mockClear();
    renditionMock.destroy.mockClear();
    bookMock.renderTo.mockClear();
    bookMock.destroy.mockClear();
    epubMock.mockClear();
    vi.stubGlobal(
      'fetch',
      vi.fn(async (): Promise<{ ok: boolean; arrayBuffer: () => Promise<ArrayBuffer> }> => ({
        ok: true,
        arrayBuffer: async (): Promise<ArrayBuffer> => new ArrayBuffer(16),
      })),
    );
  });

  afterEach((): void => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('挂载后用 ArrayBuffer 构建 Book 并渲染到宿主容器', async () => {
    const bridge: ReaderBridge = {};
    const wrapper = mount(EpubRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();
    await flushPromises();

    expect(epubMock).toHaveBeenCalledTimes(1);
    expect(bookMock.renderTo).toHaveBeenCalledTimes(1);
    expect(bookMock.renderTo.mock.calls[0]?.[0].dataset['testid']).toBe('epub-renderer');
    expect(wrapper.find('[data-testid="epub-renderer"]').exists()).toBe(true);
  });

  it('NCX 导航异步就绪后通过 onToc 交付目录（label 去空白、target 为 href）', async () => {
    const tocItems: ReaderTocItem[] = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          onToc: (items: ReaderTocItem[]): void => {
            tocItems.push(...items);
          },
        }),
        bridge,
      },
    });
    await flushPromises();
    await flushPromises();

    expect(tocItems).toEqual([
      { title: '第一章', target: 'chapter1.xhtml' },
      { title: '第二章', target: 'chapter2.xhtml' },
    ]);
  });

  it('relocated 事件回传进度（百分比 + CFI + spine 序号，§7-8）', async () => {
    const progressList: Array<{ position: number; cfi?: string; spineIndex?: number }> = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({
              position: progress.position,
              cfi: progress.cfi,
              spineIndex: progress.spineIndex,
            });
          },
        }),
        bridge,
      },
    });
    await flushPromises();

    const relocatedHandler = renditionMock.on.mock.calls.find(
      (call): boolean => call[0] === 'relocated',
    )?.[1];
    expect(typeof relocatedHandler).toBe('function');
    (relocatedHandler as (location: unknown) => void)({
      start: { index: 1, percentage: 0.42, cfi: 'epubcfi(/6/4)' },
    });
    expect(progressList[0]).toEqual({ position: 42, cfi: 'epubcfi(/6/4)', spineIndex: 1 });
  });

  it('relocated 缺少 percentage 时按 spine 序号估算展示百分比（B-8）', async () => {
    const progressList: Array<{ position: number; cfi?: string; spineIndex?: number }> = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({
              position: progress.position,
              cfi: progress.cfi,
              spineIndex: progress.spineIndex,
            });
          },
        }),
        bridge,
      },
    });
    await flushPromises();

    const relocatedHandler = renditionMock.on.mock.calls.find(
      (call): boolean => call[0] === 'relocated',
    )?.[1];
    // 真实数据流：locations.generate() 未启用 → percentage undefined；
    // index=2 / 总 5 章 → (2+1)/5 = 60%，不再回传 0%
    (relocatedHandler as (location: unknown) => void)({
      start: { index: 2, cfi: 'epubcfi(/6/4)' },
    });
    expect(progressList[0]).toEqual({ position: 60, cfi: 'epubcfi(/6/4)', spineIndex: 2 });
  });

  it('percentage 为 0（定义值）时不得短路回传 0%，必须走 spine 估算（B-8 终守卫）', async () => {
    const progressList: Array<{ position: number; cfi?: string; spineIndex?: number }> = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({
              position: progress.position,
              cfi: progress.cfi,
              spineIndex: progress.spineIndex,
            });
          },
        }),
        bridge,
      },
    });
    await flushPromises();

    const relocatedHandler = renditionMock.on.mock.calls.find(
      (call): boolean => call[0] === 'relocated',
    )?.[1];
    // QA 实证：epub.js 事件把 start.percentage 以定义值 0 上报（非 undefined），
    // 旧实现 typeof === 'number' 短路返回 0；守卫后 index=2 / 5 章 → 60%
    (relocatedHandler as (location: unknown) => void)({
      start: { percentage: 0, index: 2, cfi: 'epubcfi(/6/4)' },
    });
    expect(progressList[0]).toEqual({ position: 60, cfi: 'epubcfi(/6/4)', spineIndex: 2 });
  });

  it('spine 未就绪时跳过进度回传（不回传 0%）', async () => {
    const progressList: Array<{ position: number }> = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({ position: progress.position });
          },
        }),
        bridge,
      },
    });
    await flushPromises();

    const relocatedHandler = renditionMock.on.mock.calls.find(
      (call): boolean => call[0] === 'relocated',
    )?.[1];
    (relocatedHandler as (location: unknown) => void)({ start: {} });
    expect(progressList).toEqual([]);
  });

  it('bridge.goto 委托 rendition.display', async () => {
    const bridge: ReaderBridge = {};
    const wrapper = mount(EpubRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();

    bridge.goto?.('epubcfi(/6/8)');
    expect(renditionMock.display).toHaveBeenCalledWith('epubcfi(/6/8)');
    wrapper.unmount();
  });

  it('无 CFI 时按 §7-8 spine 序号（0 起）恢复定位', async () => {
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          initialProgress: { uuid: 'epub-uuid', position: 2, updatedAt: 'T0' },
        }),
        bridge,
      },
    });
    await flushPromises();
    await flushPromises();

    expect(renditionMock.display).toHaveBeenCalledWith(2);
  });

  it('初始进度含 CFI 时按 CFI 恢复定位', async () => {
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          initialProgress: {
            uuid: 'epub-uuid',
            position: 40,
            updatedAt: 'T0',
            cfi: 'epubcfi(/6/4)',
          },
        }),
        bridge,
      },
    });
    await flushPromises();
    await flushPromises();

    expect(renditionMock.display).toHaveBeenCalledWith('epubcfi(/6/4)');
  });

  it('恢复定位完成后补发 currentLocation 进度（工具栏百分比同步，B-8）', async () => {
    const progressList: Array<{ position: number; cfi?: string; spineIndex?: number }> = [];
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, {
      props: {
        ctx: makeCtx({
          initialProgress: {
            uuid: 'epub-uuid',
            position: 40,
            updatedAt: 'T0',
            cfi: 'epubcfi(/6/4)',
          },
          onProgress: (progress): void => {
            progressList.push({
              position: progress.position,
              cfi: progress.cfi,
              spineIndex: progress.spineIndex,
            });
          },
        }),
        bridge,
      },
    });
    await flushPromises();
    await flushPromises();

    expect(renditionMock.currentLocation).toHaveBeenCalledTimes(1);
    // 真实数据流（无 percentage）：index=2 / 总 5 章 → (2+1)/5 = 60%，不再是 0%
    expect(progressList.at(-1)).toEqual({ position: 60, cfi: 'epubcfi(/6/4)', spineIndex: 2 });
  });

  it('无初始进度时不补发 currentLocation（交由 relocated 事件驱动）', async () => {
    const bridge: ReaderBridge = {};
    mount(EpubRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();
    await flushPromises();

    expect(renditionMock.currentLocation).not.toHaveBeenCalled();
  });

  it('卸载时 destroy 无泄漏', async () => {
    const bridge: ReaderBridge = {};
    const wrapper = mount(EpubRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();

    wrapper.unmount();
    expect(renditionMock.destroy).toHaveBeenCalledTimes(1);
    expect(bookMock.destroy).toHaveBeenCalledTimes(1);
  });
});
