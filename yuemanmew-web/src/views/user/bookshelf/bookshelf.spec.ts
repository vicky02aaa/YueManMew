import { beforeEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import { createPinia, setActivePinia } from 'pinia';
import dayjs from 'dayjs';
import Bookshelf from './Index.vue';
import { useBookshelfStore, type BookshelfEntry } from '@/store/modules/bookshelf';

const { pushSpy, getBookMock, removeBookMock } = vi.hoisted(() => ({
  pushSpy: vi.fn((_target: string): void => undefined),
  getBookMock: vi.fn(async (uuid: string): Promise<BookVO> => ({
    id: '11',
    uuid,
    title: '书 A',
    author: null,
    format: 'EPUB',
    fileSize: 1024,
  })),
  removeBookMock: vi.fn(async (_id: string): Promise<void> => undefined),
}));

vi.mock('vue-router', (): Record<string, unknown> => ({
  useRouter: (): { push: (target: string) => void } => ({ push: pushSpy }),
}));
vi.mock('@/api/modules/book', (): Record<string, unknown> => ({
  getBook: getBookMock,
  removeBook: removeBookMock,
}));

function mountPage(): ReturnType<typeof mount> {
  const pinia = createPinia();
  setActivePinia(pinia);
  return mount(Bookshelf, { global: { plugins: [pinia] } });
}

function entryOf(uuid: string, overrides?: Partial<BookshelfEntry>): BookshelfEntry {
  return {
    uuid,
    title: `书 ${uuid}`,
    format: 'EPUB',
    fileSize: 1024,
    createdAt: '2026-12-14T00:00:00.000Z',
    addedAt: '2026-12-14T08:30:00.000Z',
    ...overrides,
  };
}

describe('书架页（F18：列表/打开/删除/空态）', () => {
  beforeEach((): void => {
    window.localStorage.clear();
    pushSpy.mockClear();
    getBookMock.mockClear();
    removeBookMock.mockClear();
    setActivePinia(createPinia());
  });

  it('渲染本地书架列表：书名/格式徽标/大小/时间', () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1', { title: '三体', format: 'EPUB', fileSize: 1024 }));
    store.add(
      entryOf('uuid-2', { title: '讲义', format: 'PDF', fileSize: 2048, author: '刘老师' }),
    );

    const wrapper = mountPage();

    const items = wrapper.findAll('[data-testid="bookshelf-item"]');
    expect(items).toHaveLength(2);
    expect(items[0]?.find('[data-testid="bookshelf-title"]').text()).toBe('三体');
    expect(items[0]?.find('[data-testid="bookshelf-format"]').text()).toBe('EPUB 电子书');
    expect(items[0]?.find('[data-testid="bookshelf-size"]').text()).toBe('1.0 KB');
    expect(items[0]?.find('[data-testid="bookshelf-time"]').text()).toBe(
      dayjs('2026-12-14T08:30:00.000Z').format('YYYY-MM-DD HH:mm'),
    );
    expect(items[1]?.find('[data-testid="bookshelf-author"]').text()).toBe('刘老师');
    wrapper.unmount();
  });

  it('打开条目跳转 /read/:uuid（T1.7-②）', async () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));
    const wrapper = mountPage();

    await wrapper.find('[data-testid="bookshelf-open"]').trigger('click');

    expect(pushSpy).toHaveBeenCalledWith('/read/uuid-1');
    wrapper.unmount();
  });

  it('删除：先调后端 DELETE（uuid→id→remove）再移除本地记录', async () => {
    const wrapper = mountPage();
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));
    store.add(entryOf('uuid-2'));
    await flushPromises();

    await wrapper.findAll('[data-testid="bookshelf-delete"]')[0]?.trigger('click');
    await flushPromises();

    expect(getBookMock).toHaveBeenCalledWith('uuid-1');
    expect(removeBookMock).toHaveBeenCalledWith('11');
    expect(store.entries.map((item: BookshelfEntry): string => item.uuid)).toEqual(['uuid-2']);
    expect(wrapper.find('[data-testid="bookshelf-delete-warning"]').exists()).toBe(false);
    wrapper.unmount();
  });

  it('后端删除失败时仍移除本地记录并给出警告（T1.7-③ 本地语义）', async () => {
    getBookMock.mockRejectedValueOnce(new Error('网络不可用'));
    const wrapper = mountPage();
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));
    await flushPromises();

    await wrapper.find('[data-testid="bookshelf-delete"]').trigger('click');
    await flushPromises();

    expect(removeBookMock).not.toHaveBeenCalled();
    expect(store.entries).toHaveLength(0);
    expect(wrapper.find('[data-testid="bookshelf-delete-warning"]').exists()).toBe(true);
    wrapper.unmount();
  });

  it('空书架展示空态并引导去上传页', async () => {
    const wrapper = mountPage();

    expect(wrapper.find('[data-testid="bookshelf-empty"]').exists()).toBe(true);
    await wrapper.find('[data-testid="bookshelf-goto-upload"]').trigger('click');
    expect(pushSpy).toHaveBeenCalledWith('/upload');
    wrapper.unmount();
  });
});
