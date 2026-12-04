import { createRouter, createWebHistory } from 'vue-router'
import AnalysisView from '../views/AnalysisView.vue'
import HistoryView from '../views/HistoryView.vue'

const routes = [
  { path: '/', name: 'analysis', component: AnalysisView },
  { path: '/tasks/:id', name: 'task-detail', component: AnalysisView },
  { path: '/history', name: 'history', component: HistoryView }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
