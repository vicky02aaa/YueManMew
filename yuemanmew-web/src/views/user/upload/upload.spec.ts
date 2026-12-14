import { beforeEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import { createPinia, setActivePinia } from 'pinia';
import { defineComponent, h } from 'vue';
import Upload from './Index.vue';
import { useBookshelfStore } from '@/store/modules/bookshelf';

const { uploadBookMock } = vi.hoisted(() => {
  const uploadBookMock = vi.fn(
    (_payload: { file: File }, onProgress?: (percent: number) => void): Promise<BookVO> => {
      onProgress?.(100);
      return Promise.resolve({
        id: '1',
        uuid: 'up-1',
        title: '上传书',
        author: '作者',
        format: 'EPUB',
        fileSize: 2048,
        createdAt: '2026-12-14T02:00:00.000Z',
      });
    },
  );
  return { uploadBookMock };
});

vi.mock('@/api/modules/book', (): Record<string, unknown> => ({ uploadBook: uploadBookMock }));

/** Progress 组件桩：透传 percent 便于断言（a-progress 由页面显式引入）。 */
const ProgressStub = defineComponent({
  name: 'ProgressStub',
  props: { percent: { type: Number, default: 0 } },
  setup(props) {
    return (): unknown => h('div', { 'data-testid': 'upload-progress' }, String(props.percent));
  },
});

function fileOf(name: string, size: number): File {
  const file: File = new File(['content'], name, { type: 'application/octet-stream' });
  Object.defineProperty(file, 'size', { value: size });
  return file;
}

async function chooseFile(wrapper: ReturnType<typeof mount>, file: File): Promise<void> {
  const input = wrapper.find('input[type="file"]');
  Object.defineProperty(input.element, 'files', { value: [file], configurable: true });
  await input.trigger('change');
}

function mountPage(): ReturnType<typeof mount> {
  const pinia = createPinia();
  setActivePinia(pinia);
  return mount(Upload, {
    global: { plugins: [pinia], stubs: { AProgress: ProgressStub, Progress: ProgressStub } },
  });
}

describe('上传页（F17/F22：预校验拦截 + 进度 + 写书架）', () => {
  beforeEach((): void => {
    window.localStorage.clear();
    uploadBookMock.mockClear();
    setActivePinia(createPinia());
  });

  it('非白名单文件被拦截且零网络调用（T1.7-④）', async () => {
    const wrapper = mountPage();
    await chooseFile(wrapper, fileOf('virus.exe', 100));
    await flushPromises();

    expect(uploadBookMock).not.toHaveBeenCalled();
    expect(wrapper.find('[data-testid="upload-error"]').text()).toContain('不支持');
  });

  it('超过 500MB 的文件被拦截且零网络调用', async () => {
    const wrapper = mountPage();
    await chooseFile(wrapper, fileOf('big.epub', 501 * 1024 * 1024));
    await flushPromises();

    expect(uploadBookMock).not.toHaveBeenCalled();
    expect(wrapper.find('[data-testid="upload-error"]').text()).toContain('超过');
  });

  it('上传成功：进度到 100 且写入本地书架（§7-7 结构）', async () => {
    const wrapper = mountPage();
    const file: File = fileOf('book.epub', 1024);
    await chooseFile(wrapper, file);
    await flushPromises();

    expect(uploadBookMock).toHaveBeenCalledTimes(1);
    expect((uploadBookMock.mock.calls[0]?.[0] as { file: File }).file).toBe(file);
    expect(wrapper.find('[data-testid="upload-progress"]').text()).toBe('100');
    expect(wrapper.find('[data-testid="upload-success"]').exists()).toBe(true);

    const store = useBookshelfStore();
    expect(store.entries).toEqual([
      {
        uuid: 'up-1',
        title: '上传书',
        author: '作者',
        format: 'EPUB',
        fileSize: 2048,
        createdAt: '2026-12-14T02:00:00.000Z',
        addedAt: expect.any(String),
      },
    ]);
    wrapper.unmount();
  });

  it('上传失败展示错误并提供重试，重试复用同一文件', async () => {
    uploadBookMock
      .mockImplementationOnce(
        (_payload: { file: File }, onProgress?: (percent: number) => void): Promise<BookVO> => {
          onProgress?.(30);
          return Promise.reject(new Error('网络中断'));
        },
      )
      .mockImplementationOnce((): Promise<BookVO> => {
        return Promise.resolve({
          id: '2',
          uuid: 'up-2',
          title: '重试书',
          author: null,
          format: 'PDF',
          fileSize: 4096,
          createdAt: '2026-12-14T03:00:00.000Z',
        });
      });
    const wrapper = mountPage();
    const file: File = fileOf('book.pdf', 2048);
    await chooseFile(wrapper, file);
    await flushPromises();

    expect(wrapper.find('[data-testid="upload-error"]').text()).toContain('网络中断');
    expect(wrapper.find('[data-testid="upload-progress"]').text()).toBe('30');

    await wrapper.find('[data-testid="upload-retry"]').trigger('click');
    await flushPromises();

    expect(uploadBookMock).toHaveBeenCalledTimes(2);
    expect((uploadBookMock.mock.calls[1]?.[0] as { file: File }).file).toBe(file);
    expect(wrapper.find('[data-testid="upload-success"]').exists()).toBe(true);
    wrapper.unmount();
  });
});
