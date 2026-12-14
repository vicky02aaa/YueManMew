<template>
  <div
    class="file-drop-zone"
    :class="{ 'file-drop-zone--active': dragging }"
    data-testid="file-drop-zone"
    role="button"
    tabindex="0"
    @click="openPicker"
    @keydown.enter="openPicker"
    @dragover.prevent="dragging = true"
    @dragleave.prevent="dragging = false"
    @drop.prevent="onDrop"
  >
    <input
      ref="inputRef"
      class="file-drop-zone__input"
      type="file"
      :accept="accept"
      @change="onChange"
    />
    <p class="file-drop-zone__title">点击选择或拖拽文件到此处</p>
    <p class="file-drop-zone__hint">支持 {{ accept }} 格式，单个文件不超过 {{ maxUploadMb }}MB</p>
  </div>
</template>

<script lang="ts">
import { defineComponent, ref } from 'vue';
import { isAllowedFile, isWithinSizeLimit } from '@/utils/file';

/**
 * F16 拖拽/点击选文件组件：后缀 + 大小前端预校验（失败不发请求）。
 * 仅交付通过校验的 File；拒绝原因经 reject 事件交由页面展示。
 */
export default defineComponent({
  name: 'FileDropZone',
  props: {
    disabled: { type: Boolean, default: false },
    maxUploadMb: { type: Number, default: 500 },
  },
  emits: {
    select: (file: File): boolean => file instanceof File,
    reject: (reason: string): boolean => reason.length > 0,
  },
  setup(props, { emit }) {
    const inputRef = ref<HTMLInputElement | null>(null);
    const dragging = ref<boolean>(false);
    const accept: string = '.epub,.pdf,.txt';

    /** 校验并交付；失败发 reject 且不发任何网络请求。 */
    function acceptFile(file: File | undefined | null): void {
      if (props.disabled || !file) {
        return;
      }
      if (!isAllowedFile(file.name)) {
        emit('reject', `不支持的文件类型：${file.name}（仅支持 EPUB / PDF / TXT）`);
        return;
      }
      if (!isWithinSizeLimit(file.size, props.maxUploadMb)) {
        emit('reject', `文件超过 ${props.maxUploadMb}MB 上限：${file.name}`);
        return;
      }
      emit('select', file);
    }

    function openPicker(): void {
      if (!props.disabled) {
        inputRef.value?.click();
      }
    }

    function onChange(event: Event): void {
      const target: HTMLInputElement = event.target as HTMLInputElement;
      acceptFile(target.files?.[0]);
      target.value = '';
    }

    function onDrop(event: DragEvent): void {
      dragging.value = false;
      acceptFile(event.dataTransfer?.files?.[0]);
    }

    return { inputRef, dragging, accept, openPicker, onChange, onDrop };
  },
});
</script>

<style lang="less" scoped>
@import '../../styles/variables.less';

.file-drop-zone {
  padding: @space-xl 0;
  border: 2px dashed @border-color;
  border-radius: 8px;
  text-align: center;
  cursor: pointer;

  &--active,
  &:hover {
    border-color: @primary-color;
    background: @surface-color;
  }

  &__input {
    display: none;
  }

  &__title {
    margin: 0 0 @space-xs;
    color: @text-color;
  }

  &__hint {
    margin: 0;
    color: @text-color-secondary;
    font-size: @font-size-sm;
  }
}
</style>
