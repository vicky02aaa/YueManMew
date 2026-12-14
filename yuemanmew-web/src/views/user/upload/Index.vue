<template>
  <section class="upload-page" data-testid="upload-page">
    <h1 class="upload-page__title">上传书籍</h1>
    <FileDropZone :disabled="uploading" @select="onSelect" @reject="onReject" />

    <div v-if="fileName" class="upload-page__uploading" data-testid="upload-uploading">
      <Progress :percent="percent" data-testid="upload-progress" />
      <span v-if="uploading" class="upload-page__uploading-text">正在上传 {{ fileName }}</span>
    </div>

    <div v-if="successTitle" class="upload-page__success" data-testid="upload-success">
      《{{ successTitle }}》上传成功，已加入书架
    </div>

    <div v-if="errorMsg" class="upload-page__error" data-testid="upload-error">
      <span>{{ errorMsg }}</span>
      <button
        v-if="retryFile"
        type="button"
        class="upload-page__retry"
        data-testid="upload-retry"
        @click="upload(retryFile)"
      >
        重试
      </button>
    </div>

    <div v-else-if="!successTitle" class="upload-page__tip" data-testid="upload-tip">
      上传成功后会自动加入本地书架
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, type Ref } from 'vue';
import { Progress } from 'ant-design-vue';
import FileDropZone from '@/components/common/FileDropZone.vue';
import { uploadBook, type UploadProgressCallback } from '@/api/modules/book';
import { useBookshelfStore } from '@/store/modules/bookshelf';

const bookshelfStore = useBookshelfStore();

const uploading: Ref<boolean> = ref(false);
const percent: Ref<number> = ref(0);
const fileName: Ref<string> = ref('');
const successTitle: Ref<string> = ref('');
const errorMsg: Ref<string> = ref('');
const retryFile: Ref<File | null> = ref(null);

/** 校验失败的展示（不发任何网络请求，T1.7-④）。 */
function onReject(reason: string): void {
  errorMsg.value = reason;
  successTitle.value = '';
  retryFile.value = null;
}

/** 执行上传：进度条 0→100，成功写本地书架（§7-7），失败保留重试入口。 */
async function upload(file: File): Promise<void> {
  uploading.value = true;
  percent.value = 0;
  fileName.value = file.name;
  errorMsg.value = '';
  successTitle.value = '';
  retryFile.value = file;
  try {
    const onProgress: UploadProgressCallback = (value: number): void => {
      percent.value = value;
    };
    const detail: BookVO = await uploadBook({ file }, onProgress);
    percent.value = 100;
    retryFile.value = null;
    successTitle.value = detail.title ?? file.name;
    bookshelfStore.add({
      uuid: detail.uuid,
      title: detail.title ?? file.name,
      author: detail.author ?? undefined,
      format: detail.format,
      fileSize: detail.fileSize,
      createdAt: detail.createdAt ?? new Date().toISOString(),
      addedAt: new Date().toISOString(),
    });
  } catch (error) {
    errorMsg.value = error instanceof Error ? error.message : '上传失败，请重试';
  } finally {
    uploading.value = false;
  }
}

function onSelect(file: File): void {
  void upload(file);
}
</script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.upload-page {
  max-width: 720px;

  &__title {
    margin: 0 0 @space-md;
    color: @text-color;
    font-size: @font-size-xl;
  }

  &__uploading {
    margin-top: @space-md;
  }

  &__uploading-text {
    color: @text-color-secondary;
    font-size: @font-size-sm;
  }

  &__success {
    margin-top: @space-md;
    padding: @space-sm @space-md;
    color: #52c41a;
    background: #f6ffed;
    border: 1px solid #b7eb8f;
    border-radius: 4px;
  }

  &__error {
    margin-top: @space-md;
    padding: @space-sm @space-md;
    color: #cf1322;
    background: #fff1f0;
    border: 1px solid #ffa39e;
    border-radius: 4px;
  }

  &__retry {
    margin-left: @space-sm;
    padding: 2px @space-sm;
    cursor: pointer;
  }

  &__tip {
    margin-top: @space-md;
    color: @text-color-secondary;
    font-size: @font-size-sm;
  }
}
</style>
