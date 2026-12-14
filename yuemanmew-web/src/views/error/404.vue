<template>
  <section class="not-found" data-testid="not-found-page">
    <h1 class="not-found__code">404</h1>
    <p class="not-found__text">页面不存在或尚未开放</p>
    <RouterLink class="not-found__link" to="/">返回首页</RouterLink>
  </section>
</template>

<script setup lang="ts"></script>

<style lang="less" scoped>
@import '../../styles/variables.less';

.not-found {
  padding: @space-xxl 0;
  text-align: center;

  &__code {
    margin: 0;
    color: @primary-color;
    font-size: 48px;
  }

  &__text {
    color: @text-color-secondary;
  }

  &__link {
    color: @primary-color;
  }
}
</style>
