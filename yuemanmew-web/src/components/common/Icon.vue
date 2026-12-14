<template>
  <span
    class="ym-icon"
    :class="`ym-icon-${name}`"
    :style="iconStyle"
    role="img"
    :aria-label="ariaLabel"
  />
</template>

<script setup lang="ts">
import { computed, type ComputedRef } from 'vue';

/** iconfont 统一封装：所有图标均通过本组件引用，禁止散布原生 <i class>。 */
const props = withDefaults(
  defineProps<{
    name: string;
    size?: string | number;
    color?: string;
    ariaLabel?: string;
  }>(),
  {
    size: '16px',
    color: '',
    ariaLabel: '',
  },
);

const iconStyle: ComputedRef<Record<string, string>> = computed((): Record<string, string> => {
  const style: Record<string, string> = {
    fontSize: typeof props.size === 'number' ? `${props.size}px` : props.size,
  };
  if (props.color !== undefined && props.color.length > 0) {
    style['color'] = props.color;
  }
  return style;
});
</script>

<style lang="less" scoped>
@import '../../styles/variables.less';

.ym-icon {
  color: @text-color;
  vertical-align: middle;
}
</style>
