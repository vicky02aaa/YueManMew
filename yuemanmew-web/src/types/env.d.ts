/// <reference types="vite/client" />

/** vue-virtual-scroller 2.0.0-beta.8 未随包发布类型声明，按官方建议进行组件级声明。 */
declare module 'vue-virtual-scroller' {
  import type { DefineComponent } from 'vue';
  export const DynamicScroller: DefineComponent<Record<string, unknown>, unknown, unknown>;
  export const DynamicScrollerItem: DefineComponent<Record<string, unknown>, unknown, unknown>;
}

/** 前端环境变量类型声明；所有键必须以 VITE_ 开头。 */
interface ImportMetaEnv {
  readonly VITE_APP_TITLE: string;
  readonly VITE_API_BASE_URL: string;
  readonly VITE_UPLOAD_MAX_MB: string;
  readonly VITE_ENABLE_ADMIN: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
