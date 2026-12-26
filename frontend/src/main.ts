/** Vue 入口。加载全局样式，创建应用并注册路由，最后将根组件挂到 index.html 中的容器。 */
import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router'
import './style.css'
createApp(App).use(router).mount('#app')
