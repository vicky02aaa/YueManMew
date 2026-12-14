import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import PdfRenderer from './PdfRenderer.vue';
import { TRACE_HEADER } from '@/api/request';
import type { ReaderBridge, ReaderContext } from './types';

const { fetchMock, getDocumentMock, pdfDocMock, pageMock } = vi.hoisted(() => {
  const pageMock = {
    getViewport: vi.fn(({ scale }: { scale: number }): { width: number; height: number } => ({
      width: 600 * scale,
      height: 800 * scale,
    })),
    render: vi.fn((): { promise: Promise<void> } => ({ promise: Promise.resolve() })),
    cleanup: vi.fn(),
  };
  const pdfDocMock = {
    numPages: 3,
    getPage: vi.fn(async (): Promise<typeof pageMock> => pageMock),
    destroy: vi.fn(async (): Promise<void> => undefined),
  };
  const getDocumentMock = vi.fn(
    (_options: Record<string, unknown>): { promise: Promise<typeof pdfDocMock> } => ({
      promise: Promise.resolve(pdfDocMock),
    }),
  );
  const fetchMock = vi.fn(
    async (_url: string): Promise<{ ok: boolean; arrayBuffer: () => Promise<ArrayBuffer> }> => ({
      ok: true,
      arrayBuffer: async (): Promise<ArrayBuffer> => new ArrayBuffer(128),
    }),
  );
  return { fetchMock, getDocumentMock, pdfDocMock, pageMock };
});

vi.mock('pdfjs-dist', (): Record<string, unknown> => ({
  getDocument: getDocumentMock,
  GlobalWorkerOptions: { workerSrc: '' },
}));
vi.mock('./pdfWorker', (): Record<string, unknown> => ({}));

function makeCtx(overrides?: Partial<ReaderContext>): ReaderContext {
  return {
    bookId: '1',
    uuid: 'pdf-uuid',
    format: 'PDF',
    container: document.createElement('div'),
    book: { title: '测试电子书', author: '张三', encoding: null, pageCount: 3 },
    ...overrides,
  };
}

describe('PdfRenderer（pdf.js 集成桥）', () => {
  beforeEach((): void => {
    fetchMock.mockClear();
    getDocumentMock.mockClear();
    pageMock.getViewport.mockClear();
    pageMock.render.mockClear();
    pageMock.cleanup.mockClear();
    pdfDocMock.getPage.mockClear();
    pdfDocMock.destroy.mockClear();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
      {} as CanvasRenderingContext2D,
    );
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach((): void => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('挂载后把内容 URL + Range 配置交给 pdfjs，且不做全量预取（T1.5-④）', async () => {
    const wrapper = mount(PdfRenderer, { props: { ctx: makeCtx(), bridge: {} } });
    await flushPromises();
    await flushPromises();

    // DEF-3：禁止全量 fetchContent 预取，改由 pdfjs 持 URL 做 HTTP Range 协商
    expect(fetchMock).not.toHaveBeenCalled();
    expect(getDocumentMock).toHaveBeenCalledTimes(1);
    const options: Record<string, unknown> = getDocumentMock.mock.calls[0]?.[0] ?? {};
    expect(String(options['url'])).toContain('/content/pdf-uuid');
    expect(options['disableAutoFetch']).toBe(true);
    // DEF-3 复修：disableStream 必须为 true，pdfjs 才走 PDFFetchStreamRangeReader
    // （初始请求即携带 Range: bytes=0-{chunk-1}），否则全量流直达浏览器
    expect(options['disableStream']).toBe(true);
    expect(options['rangeChunkSize']).toBe(64 * 1024);
    const headers = (options['httpHeaders'] ?? {}) as Record<string, string>;
    expect(headers[TRACE_HEADER]).toBeTruthy();
    expect(pageMock.getViewport).toHaveBeenCalledWith({ scale: 1 });
    expect(pageMock.render).toHaveBeenCalledTimes(1);
    const canvas = wrapper.find('[data-testid="pdf-canvas"]');
    expect(canvas.exists()).toBe(true);
    expect(canvas.attributes()['width']).toBe('600');
    expect(canvas.attributes()['height']).toBe('800');
  });

  it('首页渲染完成回传进度（33% + 页码）', async () => {
    const progressList: Array<{ position: number; page?: number }> = [];
    mount(PdfRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({ position: progress.position, page: progress.page });
          },
        }),
        bridge: {},
      },
    });
    await flushPromises();
    await flushPromises();

    expect(progressList[0]).toEqual({ position: 33, page: 1 });
  });

  it('初始进度为页码时直接渲染该页（§7-8：PDF position=页码，1 起）', async () => {
    const progressList: Array<{ position: number; page?: number }> = [];
    mount(PdfRenderer, {
      props: {
        ctx: makeCtx({
          initialProgress: { uuid: 'pdf-uuid', position: 2, updatedAt: 'T0' },
          onProgress: (progress): void => {
            progressList.push({ position: progress.position, page: progress.page });
          },
        }),
        bridge: {},
      },
    });
    await flushPromises();
    await flushPromises();

    expect(pdfDocMock.getPage).toHaveBeenCalledTimes(1);
    expect(pdfDocMock.getPage).toHaveBeenCalledWith(2);
    expect(progressList[0]).toEqual({ position: 67, page: 2 });
  });

  it('点击下一页渲染第 2 页并回传 67% 进度', async () => {
    const progressList: Array<{ position: number; page?: number }> = [];
    const wrapper = mount(PdfRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({ position: progress.position, page: progress.page });
          },
        }),
        bridge: {},
      },
    });
    await flushPromises();

    await wrapper.find('[data-testid="pdf-next"]').trigger('click');
    await flushPromises();

    expect(pdfDocMock.getPage).toHaveBeenLastCalledWith(2);
    expect(progressList.at(-1)).toEqual({ position: 67, page: 2 });
  });

  it('放大后以更大的 scale 重绘当前页', async () => {
    const wrapper = mount(PdfRenderer, { props: { ctx: makeCtx(), bridge: {} } });
    await flushPromises();

    await wrapper.find('[data-testid="pdf-zoom-in"]').trigger('click');
    await flushPromises();

    const calls = pageMock.getViewport.mock.calls;
    expect(calls.at(-1)?.[0]).toEqual({ scale: 1.25 });
  });

  it('bridge.goto 按目标页码跳转', async () => {
    const bridge: ReaderBridge = {};
    mount(PdfRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();

    bridge.goto?.('2');
    await flushPromises();

    expect(pdfDocMock.getPage).toHaveBeenLastCalledWith(2);
  });

  it('卸载时销毁 pdf 文档无泄漏', async () => {
    const wrapper = mount(PdfRenderer, { props: { ctx: makeCtx(), bridge: {} } });
    await flushPromises();

    wrapper.unmount();
    expect(pdfDocMock.destroy).toHaveBeenCalledTimes(1);
  });
});
