<template>
  <section class="panel reveal">
    <div class="section-head">
      <span class="section-title">流程</span>
      <span v-if="statusName" class="hint">{{ statusName }}</span>
    </div>

    <ol class="track">
      <li v-for="node in nodes" :key="node.key" class="node" :class="node.state">
        <span class="dot" aria-hidden="true"></span>
        <div class="node-body">
          <span class="node-name">{{ node.key }}</span>
          <span class="node-desc">{{ node.text }}</span>
        </div>
      </li>
    </ol>
  </section>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  status: { type: String, default: 'CREATED' },
  statusName: { type: String, default: '' },
  debateTriggered: { type: Boolean, default: false }
})

const ORDER = [
  { key: 'RESEARCH', pending: '四视角并行研究', done: '四视角已完成', active: '四视角进行中' },
  { key: 'DEBATE', pending: '分歧触发对抗辩论', done: '辩论已完成', active: '多空辩论中', skipped: '未触发辩论' },
  { key: 'SYNTHESIZE', pending: '主管综合研判', done: '综合已完成', active: '主管撰写中' },
  { key: 'REPORT', pending: '结构化报告', done: '报告已生成', active: '报告生成中' }
]

// 状态到进度的映射：index 表示进行到第几个节点，-1 表示未开始
const PROGRESS = {
  CREATED: { index: -1, finished: false },
  RESEARCHING: { index: 0, finished: false },
  RESEARCHED: { index: 0, finished: true },
  DEBATING: { index: 1, finished: false },
  DEBATED: { index: 1, finished: true },
  SYNTHESIZING: { index: 2, finished: false },
  COMPLETED: { index: 3, finished: true },
  FAILED: { index: -1, finished: false }
}

const nodes = computed(() => {
  const progress = PROGRESS[props.status] || PROGRESS.CREATED
  const afterDebate = ['DEBATED', 'SYNTHESIZING', 'COMPLETED'].includes(props.status)
  return ORDER.map((node, index) => {
    let state = 'pending'
    if (progress.index > index) {
      state = 'done'
    } else if (progress.index === index) {
      state = progress.finished ? 'done' : 'active'
    }
    // 辩论未触发时标为跳过
    if (node.key === 'DEBATE' && afterDebate && !props.debateTriggered) {
      state = 'skipped'
    }
    const text = state === 'done' ? node.done
      : state === 'active' ? node.active
        : state === 'skipped' ? node.skipped
          : node.pending
    return { ...node, state, text }
  })
})
</script>

<style scoped>
.track {
  margin: var(--space-2) 0 0;
  padding: 0;
  list-style: none;
}

.node {
  position: relative;
  display: flex;
  gap: var(--space-3);
  padding-bottom: var(--space-4);
}

.node:last-child {
  padding-bottom: 0;
}

.node::before {
  content: '';
  position: absolute;
  left: 5px;
  top: 14px;
  bottom: 0;
  width: 1px;
  background: var(--color-border);
}

.node:last-child::before {
  display: none;
}

.dot {
  position: relative;
  z-index: 1;
  width: 11px;
  height: 11px;
  margin-top: 3px;
  flex: none;
  border-radius: 50%;
  border: 1px solid var(--color-border-strong);
  background: var(--color-surface);
}

.node-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.node-name {
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 0.06em;
  color: var(--color-muted);
}

.node-desc {
  font-size: var(--fs-xs);
  color: var(--color-text-soft);
}

.node.done .dot {
  border-color: var(--color-accent);
  background: var(--color-accent);
}

.node.done .node-name,
.node.done .node-desc {
  color: var(--color-text);
}

.node.active .dot {
  border-color: var(--color-accent);
  background: var(--color-accent);
  box-shadow: 0 0 0 4px var(--color-accent-soft);
  animation: pulse 1.6s ease-in-out infinite;
}

.node.active .node-name {
  color: var(--color-accent);
}

.node.skipped .dot {
  border-style: dashed;
}

.node.skipped .node-desc {
  color: var(--color-muted);
}

@keyframes pulse {
  0%, 100% {
    box-shadow: 0 0 0 3px var(--color-accent-soft);
  }
  50% {
    box-shadow: 0 0 0 6px var(--color-accent-soft);
  }
}

@media (prefers-reduced-motion: reduce) {
  .node.active .dot {
    animation: none;
  }
}
</style>
