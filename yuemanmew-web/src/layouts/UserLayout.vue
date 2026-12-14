<template>
  <div class="user-layout" data-testid="user-layout">
    <header class="user-layout__header">
      <RouterLink class="user-layout__brand" to="/">{{ appTitle }}</RouterLink>
      <nav class="user-layout__nav">
        <RouterLink to="/">书架</RouterLink>
        <RouterLink to="/upload">上传</RouterLink>
      </nav>
    </header>
    <main class="user-layout__content">
      <RouterView />
    </main>
  </div>
</template>

<script setup lang="ts">
const appTitle: string = import.meta.env.VITE_APP_TITLE || '阅漫喵';
</script>

<style lang="less" scoped>
@import '../styles/variables.less';

.user-layout {
  display: flex;
  min-height: 100%;
  flex-direction: column;
  background: @bg-color;

  &__header {
    display: flex;
    height: @header-height;
    align-items: center;
    justify-content: space-between;
    padding: 0 @page-padding;
    border-bottom: 1px solid @border-color;
    background: @surface-color;
  }

  &__brand {
    color: @primary-color;
    font-size: @font-size-lg;
    font-weight: 600;
    text-decoration: none;
  }

  &__nav {
    display: flex;
    gap: @space-lg;

    a {
      color: @text-color;
      text-decoration: none;

      &:hover {
        color: @primary-color;
      }
    }
  }

  &__content {
    flex: 1;
    padding: @page-padding;
  }
}
</style>
