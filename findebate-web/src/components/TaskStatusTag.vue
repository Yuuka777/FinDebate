<template>
  <span class="status" :class="tone">{{ statusName || status }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  status: { type: String, default: '' },
  statusName: { type: String, default: '' }
})

const toneMap = {
  CREATED: 'idle',
  RESEARCHING: 'active',
  RESEARCHED: 'active',
  DEBATING: 'warn',
  DEBATED: 'warn',
  SYNTHESIZING: 'active',
  COMPLETED: 'done',
  FAILED: 'fail'
}

const tone = computed(() => toneMap[props.status] || 'idle')
</script>

<style scoped>
.status {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
}

.status::before {
  content: '';
  width: 6px;
  height: 6px;
  margin-right: 6px;
  border-radius: 50%;
  background: currentColor;
}

.idle {
  color: var(--color-muted);
  background: var(--color-surface-3);
}

.active {
  color: #1d4ed8;
  background: rgba(37, 99, 235, 0.1);
}

.warn {
  color: #b45309;
  background: rgba(217, 119, 6, 0.12);
}

.done {
  color: #047857;
  background: rgba(5, 150, 105, 0.12);
}

.fail {
  color: var(--color-accent-strong);
  background: var(--color-accent-soft);
}
</style>
