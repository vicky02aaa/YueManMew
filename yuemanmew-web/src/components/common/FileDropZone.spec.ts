import { beforeEach, describe, expect, it } from 'vitest';
import { mount } from '@vue/test-utils';
import FileDropZone from './FileDropZone.vue';

function fileOf(name: string, size: number): File {
  const file: File = new File(['content'], name, { type: 'application/octet-stream' });
  Object.defineProperty(file, 'size', { value: size });
  return file;
}

/** 把文件塞进隐藏 input 并触发 change。 */
async function chooseFile(wrapper: ReturnType<typeof mount>, file: File): Promise<void> {
  const input = wrapper.find('input[type="file"]');
  Object.defineProperty(input.element, 'files', { value: [file], configurable: true });
  await input.trigger('change');
}

describe('FileDropZone（F16：拖拽/点击选文件 + 前端预校验）', () => {
  beforeEach((): void => {
    window.localStorage.clear();
  });

  it('change 事件交付合法文件（EPUB）', async () => {
    const wrapper = mount(FileDropZone);
    const file: File = fileOf('书.epub', 1024);
    await chooseFile(wrapper, file);

    expect(wrapper.emitted('select')).toHaveLength(1);
    expect(wrapper.emitted('select')?.[0]).toEqual([file]);
    expect(wrapper.emitted('reject')).toBeUndefined();
  });

  it('拖拽交付合法文件（PDF）', async () => {
    const wrapper = mount(FileDropZone);
    const file: File = fileOf('paper.pdf', 2048);
    await wrapper.find('[data-testid="file-drop-zone"]').trigger('drop', {
      dataTransfer: { files: [file] },
    });

    expect(wrapper.emitted('select')?.[0]).toEqual([file]);
  });

  it('非白名单后缀仅发 reject，不发 select', async () => {
    const wrapper = mount(FileDropZone);
    await chooseFile(wrapper, fileOf('virus.exe', 100));

    expect(wrapper.emitted('select')).toBeUndefined();
    expect(wrapper.emitted('reject')?.[0]?.[0]).toContain('不支持');
  });

  it('超过 500MB 仅发 reject，不发 select（T1.7-④ 不发请求的基座）', async () => {
    const wrapper = mount(FileDropZone);
    await chooseFile(wrapper, fileOf('big.epub', 501 * 1024 * 1024));

    expect(wrapper.emitted('select')).toBeUndefined();
    expect(wrapper.emitted('reject')?.[0]?.[0]).toContain('超过');
  });
});
