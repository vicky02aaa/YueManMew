<template>
  <section class="reader-skeleton" data-testid="reader-page">
    <h1 class="reader-skeleton__title">阅读器容器（阶段0 骨架）</h1>
    <p class="reader-skeleton__book">当前书籍 ID：{{ bookId }}</p>
    <!-- 阶段1 在此按 format 从 components/readers/registry.ts 取渲染器并调用 render() -->
  </section>
</template>

<script setup lang="ts">
import { computed, type ComputedRef } from 'vue';
import { useRoute } from 'vue-router';

const route: ReturnType<typeof useRoute> = useRoute();
const bookId: ComputedRef<string> = computed((): string => {
  const raw: unknown = route.params['bookId'];
  if (typeof raw === 'string') {
    return raw;
  }
  if (Array.isArray(raw) && typeof raw[0] === 'string') {
    return raw[0];
  }
  return '';
});
</script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.reader-skeleton {
  padding: @page-padding;
  color: @reader-text-color;

  &__title {
    margin: 0 0 @space-md;
    font-size: @font-size-xl;
  }

  &__book {
    color: @reader-text-color;
  }
}
</style>
