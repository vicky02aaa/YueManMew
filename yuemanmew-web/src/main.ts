import { createApp } from 'vue';
import Antd from 'ant-design-vue';
import App from './App.vue';
import { createPinia } from './store';
import { router } from './router';
import Icon from './components/common/Icon.vue';
import './api/request';
import './styles/index.less';

/** 装配顺序遵循框架文档 §8.2：样式 → 应用 → Pinia → Antd → Router → 全局组件 → 请求层 → 挂载。 */
const app = createApp(App);

app.use(createPinia());
app.use(Antd);
app.use(router);
app.component('YmIcon', Icon);

// api/request 在模块加载时已注册拦截器；路由就绪钩子为阶段3 权限预留。
void router.isReady().then((): void => {
  app.mount('#app');
});
