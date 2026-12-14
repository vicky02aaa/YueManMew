/// <reference types="vite/client" />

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
