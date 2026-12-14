<template>
  <div class="blank-layout" data-testid="blank-layout">
    <RouterView />
  </div>
</template>

<script setup lang="ts"></script>

<style lang="less" scoped>
@import '../styles/variables.less';

.blank-layout {
  width: 100%;
  height: 100vh;
  margin: 0;
  padding: 0;
  overflow: hidden;
  background: @reader-bg-color;
}
</style>
