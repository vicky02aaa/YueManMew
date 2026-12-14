import { beforeEach, describe, expect, it, vi } from 'vitest';

// 渲染器模块在注册阶段只做对象构造，不打库实例；这里做最小 mock 防止 jsdom 下真实加载。
vi.mock('epubjs', (): Record<string, unknown> => ({ default: vi.fn() }));
vi.mock('pdfjs-dist', (): Record<string, unknown> => ({
  getDocument: vi.fn(),
  GlobalWorkerOptions: { workerSrc: '' },
}));
vi.mock('./pdfWorker', (): Record<string, unknown> => ({}));

import { clearRenderers, getRenderer, registeredFormats } from './registry';
import { createEpubRenderer } from './EpubRenderer.vue';
import { createPdfRenderer } from './PdfRenderer.vue';
import { createTxtRenderer } from './TxtRenderer.vue';
import { registerAllRenderers } from './index';
import type { ReaderContext } from './types';

function makeCtx(format: ReaderContext['format']): ReaderContext {
  return {
    bookId: '1',
    uuid: 'test-uuid',
    format,
    container: document.createElement('div'),
    book: { title: '测试电子书', author: '张三', encoding: null, pageCount: 3 },
  };
}

describe('readers registry（U3 注册入口）', () => {
  beforeEach((): void => {
    clearRenderers();
    registerAllRenderers();
  });

  it('注册入口注册 EPUB/PDF/TXT 三渲染器', () => {
    expect(registeredFormats()).toEqual(['EPUB', 'PDF', 'TXT']);
    expect(getRenderer('EPUB')).toBeDefined();
    expect(getRenderer('PDF')).toBeDefined();
    expect(getRenderer('TXT')).toBeDefined();
  });

  it('各渲染器 match 仅匹配自身格式且协议完整', () => {
    for (const format of ['EPUB', 'PDF', 'TXT'] as const) {
      const renderer = getRenderer(format);
      expect(renderer).toBeDefined();
      expect(renderer?.format).toBe(format);
      expect(renderer?.match(makeCtx(format))).toBe(true);
      expect(renderer?.match(makeCtx(format === 'EPUB' ? 'PDF' : 'EPUB'))).toBe(false);
      expect(typeof renderer?.render).toBe('function');
      expect(typeof renderer?.destroy).toBe('function');
      expect(typeof renderer?.goto).toBe('function');
      expect(typeof renderer?.getToc).toBe('function');
    }
  });

  it('工厂每次调用返回新实例且互不影响', () => {
    const first = createEpubRenderer();
    const second = createEpubRenderer();
    expect(first).not.toBe(second);
    first.destroy();
    expect(second.format).toBe('EPUB');

    expect(createPdfRenderer().format).toBe('PDF');
    expect(createTxtRenderer().format).toBe('TXT');
  });

  it('适配器在未渲染时 goto/getToc 安全降级', () => {
    const renderer = createTxtRenderer();
    expect(renderer.getToc?.()).toEqual([]);
    expect(() => renderer.goto?.('0')).not.toThrow();
  });
});
