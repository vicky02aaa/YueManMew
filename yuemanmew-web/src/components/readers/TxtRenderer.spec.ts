import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import TxtRenderer from './TxtRenderer.vue';
import type { ReaderBridge, ReaderContext, ReaderTocItem } from './types';

const { scrollToItemMock, fetchMock } = vi.hoisted(() => {
  const scrollToItemMock = vi.fn((_index: number): void => undefined);
  const fetchMock = vi.fn(
    async (url: string): Promise<{ ok: boolean; url: string; text: () => Promise<string> }> => ({
      ok: true,
      url,
      text: async (): Promise<string> =>
        ['第一章 开端', '正文甲', '第二章 转折', '正文乙'].join('\n'),
    }),
  );
  return { scrollToItemMock, fetchMock };
});

vi.mock('vue-virtual-scroller', async (): Promise<Record<string, unknown>> => {
  const { defineComponent, h } = await import('vue');
  const DynamicScrollerStub = defineComponent({
    name: 'DynamicScrollerStub',
    props: { items: { type: Array, required: true } },
    setup(props, { slots, expose }) {
      expose({ scrollToItem: scrollToItemMock });
      return (): unknown =>
        h(
          'div',
          { 'data-testid': 'txt-scroller' },
          (props.items as Array<{ id: number }>).map((item: { id: number }, index: number) =>
            slots.default?.({ item, index, active: true }),
          ),
        );
    },
  });
  const DynamicScrollerItemStub = defineComponent({
    name: 'DynamicScrollerItemStub',
    setup(_, { slots }) {
      return (): unknown => h('div', { class: 'stub-scroller-item' }, slots.default?.());
    },
  });
  return { DynamicScroller: DynamicScrollerStub, DynamicScrollerItem: DynamicScrollerItemStub };
});

function makeCtx(overrides?: Partial<ReaderContext>): ReaderContext {
  return {
    bookId: '1',
    uuid: 'txt-uuid',
    format: 'TXT',
    container: document.createElement('div'),
    book: { title: '测试电子书', author: '张三', encoding: 'UTF-8', pageCount: null },
    ...overrides,
  };
}

describe('TxtRenderer（虚拟滚动文本桥）', () => {
  beforeEach((): void => {
    scrollToItemMock.mockClear();
    fetchMock.mockClear();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach((): void => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('挂载后拉取 UTF-8 文本并逐行渲染', async () => {
    const wrapper = mount(TxtRenderer, { props: { ctx: makeCtx(), bridge: {} } });
    await flushPromises();
    await flushPromises();

    expect(fetchMock.mock.calls[0]?.[0]).toContain('txt-uuid');
    expect(wrapper.find('[data-testid="txt-scroller"]').exists()).toBe(true);
    const lines = wrapper.findAll('[data-testid="txt-line"]');
    expect(lines).toHaveLength(4);
    expect(lines[0]?.text()).toBe('第一章 开端');
    expect(lines[3]?.text()).toBe('正文乙');
  });

  it('章节行回传目录（title 去空白、target 为行号）', async () => {
    const tocItems: ReaderTocItem[] = [];
    mount(TxtRenderer, {
      props: {
        ctx: makeCtx({
          onToc: (items: ReaderTocItem[]): void => {
            tocItems.push(...items);
          },
        }),
        bridge: {},
      },
    });
    await flushPromises();
    await flushPromises();

    expect(tocItems).toEqual([
      { title: '第一章 开端', target: '0' },
      { title: '第二章 转折', target: '2' },
    ]);
  });

  it('滚动窗口变化回传展示百分比与 §7-8 万分比', async () => {
    const progressList: Array<{ position: number; permyriad?: number }> = [];
    const wrapper = mount(TxtRenderer, {
      props: {
        ctx: makeCtx({
          onProgress: (progress): void => {
            progressList.push({ position: progress.position, permyriad: progress.permyriad });
          },
        }),
        bridge: {},
      },
    });
    await flushPromises();

    const scroller = wrapper.findComponent({ name: 'DynamicScrollerStub' });
    expect(scroller.exists()).toBe(true);
    scroller.vm.$emit('update', 2);
    expect(progressList).toEqual([{ position: 50, permyriad: 5000 }]);
  });

  it('bridge.goto 滚动到指定章节行', async () => {
    const bridge: ReaderBridge = {};
    const wrapper = mount(TxtRenderer, { props: { ctx: makeCtx(), bridge } });
    await flushPromises();

    bridge.goto?.('3');
    expect(scrollToItemMock).toHaveBeenCalledWith(3);
    wrapper.unmount();
  });

  it('初始进度按 §7-8 万分比恢复到对应行', async () => {
    const bridge: ReaderBridge = {};
    mount(TxtRenderer, {
      props: {
        ctx: makeCtx({
          initialProgress: { uuid: 'txt-uuid', position: 5000, updatedAt: 'T0' },
        }),
        bridge,
      },
    });
    await flushPromises();

    expect(scrollToItemMock).toHaveBeenCalledWith(2);
  });

  it('空内容时展示占位提示', async () => {
    fetchMock.mockImplementation(
      async (url: string): Promise<{ ok: boolean; url: string; text: () => Promise<string> }> => ({
        ok: true,
        url,
        text: async (): Promise<string> => '',
      }),
    );
    const wrapper = mount(TxtRenderer, { props: { ctx: makeCtx(), bridge: {} } });
    await flushPromises();

    expect(wrapper.find('[data-testid="txt-empty"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="txt-scroller"]').exists()).toBe(false);
  });
});
