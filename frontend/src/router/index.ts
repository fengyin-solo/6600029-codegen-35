import { createRouter, createWebHashHistory } from 'vue-router';

const routes = [
  {
    path: '/',
    name: 'planner',
    component: () => import('../App.vue'),
  },
  {
    path: '/share/:token',
    name: 'share-preview',
    component: () => import('../views/SharePreview.vue'),
    props: true,
  },
];

const router = createRouter({
  history: createWebHashHistory(),
  routes,
});

export default router;
