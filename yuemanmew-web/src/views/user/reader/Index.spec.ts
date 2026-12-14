import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import { createPinia } from 'pinia';
import Index from './Index.vue';
import { registerRenderer, clearRenderers } from '@/components/readers/registry';
import type { ReaderContext, ReaderRenderer, ReaderTocItem } from '@/components/readers/types';

const { getBookMock, renderSpy, gotoSpy, destroySpy } = vi.hoisted(() => {
  const getBookMock = vi.fn(async (uuid: string): Promise<BookVO> => ({
    id: '1',
    uuid,
    title: '测试电子书',
    author: '张三',
    format: 'EPUB',
    fileSize: 1024,
    encoding: null,
    pageCount: 3,
  }));
  const renderSpy = vi.fn((_container: HTMLElement, _ctx: ReaderContext): void => undefined);
  const gotoSpy = vi.fn((_target: string): void => undefined);
  const destroySpy = vi.fn((): void => undefined);
  return { getBookMock, renderSpy, gotoSpy, destroySpy };
});

vi.mock('vue-router', (): Record<string, unknown> => ({
  useRoute: (): { params: Record<string, string> } => ({ params: { bookId: 'book-uuid' } }),
  useRouter: (): { back: () => void } => ({ back: (): void => undefined }),
}));
vi.mock('@/api/modules/book', (): Record<string, unknown> => ({ getBook: getBookMock }));

// 惰性渲染器桩：避免容器规格在 jsdom 中加载真实 epubjs/pdfjs/vue-virtual-scroller。
const { stubRenderers } = vi.hoisted(() => {
  const makeStub = (format: string): unknown => ({
    format,
    match: (): boolean => false,
    render: (): void => undefined,
    destroy: (): void => undefined,
  });
  return {
    stubRenderers: {
      createEpubRenderer: (): unknown => makeStub('EPUB'),
      createPdfRenderer: (): unknown => makeStub('PDF'),
      createTxtRenderer: (): unknown => makeStub('TXT'),
    },
  };
});

vi.mock('@/components/readers/EpubRenderer.vue', (): Record<string, unknown> => ({
  default: { name: 'EpubRendererStub' },
  createEpubRenderer: stubRenderers.createEpubRenderer,
}));
vi.mock('@/components/readers/PdfRenderer.vue', (): Record<string, unknown> => ({
  default: { name: 'PdfRendererStub' },
  createPdfRenderer: stubRenderers.createPdfRenderer,
}));
vi.mock('@/components/readers/TxtRenderer.vue', (): Record<string, unknown> => ({
  default: { name: 'TxtRendererStub' },
  createTxtRenderer: stubRenderers.createTxtRenderer,
}));

function registerFakeEpubRenderer(): void {
  const fake: ReaderRenderer = {
    format: 'EPUB',
    match: (ctx: ReaderContext): boolean => ctx.format === 'EPUB',
    render: renderSpy,
    destroy: destroySpy,
    goto: gotoSpy,
  };
  registerRenderer(fake);
}

describe('阅读器容器 Index.vue（按格式分派渲染器）', () => {
  beforeEach((): void => {
    getBookMock.mockClear();
    renderSpy.mockClear();
    gotoSpy.mockClear();
    destroySpy.mockClear();
    clearRenderers();
    registerFakeEpubRenderer();
    window.localStorage.clear();
  });

  afterEach((): void => {
    vi.restoreAllMocks();
  });

  it('按书籍格式查询注册表并注入完整上下文', async () => {
    const wrapper = mount(Index, { global: { plugins: [createPinia()] } });
    await flushPromises();

    expect(getBookMock).toHaveBeenCalledWith('book-uuid');
    expect(renderSpy).toHaveBeenCalledTimes(1);
    const container = renderSpy.mock.calls[0]?.[0] as HTMLElement;
    const ctx = renderSpy.mock.calls[0]?.[1] as ReaderContext;
    expect(container.dataset['testid']).toBe('reader-content');
    expect(ctx.bookId).toBe('book-uuid');
    expect(ctx.uuid).toBe('book-uuid');
    expect(ctx.format).toBe('EPUB');
    expect(typeof ctx.onProgress).toBe('function');
    expect(typeof ctx.onToc).toBe('function');
    wrapper.unmount();
  });

  it('目录回调渲染章节列表并支持跳转', async () => {
    const wrapper = mount(Index, { global: { plugins: [createPinia()] } });
    await flushPromises();

    const ctx = renderSpy.mock.calls[0]?.[1] as ReaderContext;
    const tocItems: ReaderTocItem[] = [{ title: '第一章', target: '0' }];
    ctx.onToc?.(tocItems);
    await flushPromises();

    const tocButton = wrapper.find('[data-testid="reader-toc-item"]');
    expect(tocButton.exists()).toBe(true);
    expect(tocButton.text()).toBe('第一章');
    await tocButton.trigger('click');
    expect(gotoSpy).toHaveBeenCalledWith('0');
    wrapper.unmount();
  });

  it('进度回调更新工具栏展示', async () => {
    const wrapper = mount(Index, { global: { plugins: [createPinia()] } });
    await flushPromises();

    const ctx = renderSpy.mock.calls[0]?.[1] as ReaderContext;
    ctx.onProgress?.({ position: 42 });
    await flushPromises();

    expect(wrapper.find('[data-testid="reader-progress"]').text()).toBe('42%');
    wrapper.unmount();
  });

  it('未注册对应渲染器时展示不支持占位', async () => {
    getBookMock.mockImplementation(async (uuid: string): Promise<BookVO> => ({
      id: '1',
      uuid,
      title: '测试电子书',
      author: null,
      format: 'MOBI',
      fileSize: 1024,
      encoding: null,
      pageCount: null,
    }));
    const wrapper = mount(Index, { global: { plugins: [createPinia()] } });
    await flushPromises();

    expect(wrapper.find('[data-testid="reader-unsupported"]').exists()).toBe(true);
    expect(renderSpy).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('卸载时销毁渲染器无泄漏', async () => {
    const wrapper = mount(Index, { global: { plugins: [createPinia()] } });
    await flushPromises();

    wrapper.unmount();
    expect(destroySpy).toHaveBeenCalledTimes(1);
  });
});
