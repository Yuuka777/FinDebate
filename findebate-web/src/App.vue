<template>
  <div class="shell">
    <div class="app-atmosphere" aria-hidden="true"></div>

    <aside class="side">
      <div class="brand">
        <span class="brand-mark"></span>
        <span class="brand-name">FinDebate</span>
      </div>

      <nav class="nav">
        <router-link to="/" class="nav-item" :class="{ active: activeMenu === '/' }">
          新建分析
        </router-link>
        <router-link to="/history" class="nav-item" :class="{ active: activeMenu === '/history' }">
          历史任务
        </router-link>
      </nav>

      <div class="side-foot">
        <span class="mono">8</span> 家标的
        <span class="divider"></span>
        2022–2024
      </div>
    </aside>

    <div class="workspace">
      <header class="topbar">
        <button v-if="showBack" class="back-btn" title="返回历史任务" @click="goBack">
          <svg viewBox="0 0 16 16" width="15" height="15" fill="none" stroke="currentColor"
               stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M10.5 3.5L6 8l4.5 4.5" />
          </svg>
        </button>
        <h1 class="page-title">{{ pageTitle }}</h1>
      </header>
      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => {
  if (route.path.startsWith('/history')) {
    return '/history'
  }
  // 从历史列表进入详情时，菜单仍停留在历史任务
  return route.query.from === 'history' ? '/history' : '/'
})

const showBack = computed(() => Boolean(route.params.id) && route.query.from === 'history')

function goBack() {
  router.push('/history')
}

const pageTitle = computed(() => {
  if (route.path.startsWith('/history')) {
    return '历史任务'
  }
  return route.params.id ? `任务详情 #${route.params.id}` : '分析工作台'
})
</script>

<style scoped>
.shell {
  position: relative;
  display: flex;
  height: 100%;
}

.side {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  width: 232px;
  flex-shrink: 0;
  background: var(--color-bg-soft);
  border-right: 1px solid var(--color-border);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 22px 24px 20px;
  border-bottom: 1px solid var(--color-border);
}

.brand-mark {
  width: 14px;
  height: 14px;
  background: var(--color-accent);
  border-radius: 2px;
  box-shadow: 0 0 0 4px var(--color-accent-soft);
}

.brand-name {
  font-family: var(--font-display);
  font-size: 30px;
  letter-spacing: 0.08em;
  line-height: 1;
  color: var(--color-text);
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-4) var(--space-3);
}

.nav-item {
  position: relative;
  padding: 11px 14px;
  border-radius: var(--radius-md);
  color: var(--color-muted);
  font-size: var(--fs-base);
  text-decoration: none;
  transition: background var(--dur-fast) var(--ease-out), color var(--dur-fast) var(--ease-out);
}

.nav-item:hover {
  background: var(--color-surface-2);
  color: var(--color-text);
}

.nav-item.active {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.nav-item.active::before {
  content: '';
  position: absolute;
  left: -12px;
  top: 12px;
  bottom: 12px;
  width: 2px;
  background: var(--color-accent);
}

.side-foot {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-top: auto;
  padding: var(--space-4) var(--space-5);
  border-top: 1px solid var(--color-border);
  color: var(--color-muted);
  font-size: var(--fs-xs);
  white-space: nowrap;
}

.divider {
  width: 1px;
  height: 10px;
  background: var(--color-border-strong);
}

.workspace {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  height: 64px;
  padding: 0 var(--space-6);
  border-bottom: 1px solid var(--color-border);
  background: rgba(255, 255, 255, 0.8);
  backdrop-filter: blur(8px);
}

.back-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-right: 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-soft);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out);
}

.back-btn:hover {
  color: var(--color-accent);
  border-color: var(--color-accent);
}

.page-title {
  font-size: var(--fs-md);
  font-weight: 700;
}

.content {
  flex: 1;
  padding: var(--space-5) var(--space-6) var(--space-7);
  overflow-y: auto;
}
</style>
