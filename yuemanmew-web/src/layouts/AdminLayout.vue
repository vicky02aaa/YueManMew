<template>
  <div class="admin-layout" data-testid="admin-layout">
    <header class="admin-layout__header">
      <span class="admin-layout__title">管理端（预留，阶段4 启用）</span>
    </header>
    <main class="admin-layout__content">
      <RouterView />
    </main>
  </div>
</template>

<script setup lang="ts"></script>

<style lang="less" scoped>
@import '../styles/variables.less';

.admin-layout {
  min-height: 100%;
  background: @bg-color;

  &__header {
    display: flex;
    height: @header-height;
    align-items: center;
    padding: 0 @page-padding;
    background: @surface-color;
    border-bottom: 1px solid @border-color;
  }

  &__title {
    color: @text-color;
    font-size: @font-size-lg;
  }

  &__content {
    padding: @page-padding;
  }
}
</style>
