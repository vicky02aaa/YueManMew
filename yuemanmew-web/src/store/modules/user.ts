import { defineStore } from 'pinia';
import { ref } from 'vue';

/**
 * 用户态 store 预留（阶段3 启用）。
 * 阶段0 一期全游客：不承载账号、token、登录页或权限信息，仅保留可挂载的 store 名。
 */
export const useUserStore = defineStore('user', () => {
  const enabled = ref<boolean>(false);

  function setEnabled(value: boolean): void {
    enabled.value = value;
  }

  return { enabled, setEnabled };
});
