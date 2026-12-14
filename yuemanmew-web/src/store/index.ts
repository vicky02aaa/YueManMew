import { createPinia as createPiniaRoot, type Pinia } from 'pinia';

/** Pinia 实例工厂；main.ts 在挂载前安装。 */
export function createPinia(): Pinia {
  return createPiniaRoot();
}

export default createPinia;
