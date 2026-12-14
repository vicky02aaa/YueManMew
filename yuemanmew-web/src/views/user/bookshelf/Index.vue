<template>
  <section class="bookshelf-skeleton" data-testid="bookshelf-page">
    <h1 class="bookshelf-skeleton__title">书架</h1>
    <p class="bookshelf-skeleton__hint">阶段0 骨架页，书籍列表将在阶段1 接入。</p>
  </section>
</template>

<script setup lang="ts"></script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.bookshelf-skeleton {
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
