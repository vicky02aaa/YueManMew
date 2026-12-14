<template>
  <section class="upload-skeleton" data-testid="upload-page">
    <h1 class="upload-skeleton__title">上传</h1>
    <p class="upload-skeleton__hint">阶段0 骨架页，拖拽上传将在阶段1 接入。</p>
  </section>
</template>

<script setup lang="ts"></script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.upload-skeleton {
  &__title {
    margin: 0 0 @space-md;
    color: @text-color;
    font-size: @font-size-xl;
  }

  &__hint {
    color: @text-color-secondary;
  }
}
</style>
