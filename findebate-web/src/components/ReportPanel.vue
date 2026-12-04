<template>
  <section class="panel reveal">
    <div class="section-head">
      <span class="section-title">综合报告</span>
      <span v-if="report" class="conclusion" :class="tone">{{ report.conclusionName }}</span>
      <span v-else class="hint">生成中</span>
    </div>

    <div v-if="report" class="report-meta">
      <div class="report-block">
        <span class="hint">镜像测试</span>
        <p>{{ report.mirrorTest || '-' }}</p>
      </div>
      <div class="report-block">
        <span class="hint">关键矛盾</span>
        <p>{{ report.keyTension || '-' }}</p>
      </div>
    </div>

    <div v-if="report && report.degraded" class="degrade">
      <span class="degrade-tag">降级</span>
      <span>{{ degradeText }}</span>
    </div>

    <div v-if="report && report.priceRange" class="price-grid">
      <div v-for="item in prices" :key="item.label" class="price-item">
        <span class="hint">{{ item.label }}</span>
        <span class="mono price">{{ item.value }}</span>
      </div>
    </div>

    <div class="report-body" v-html="html"></div>

    <p v-if="report && report.disclaimer" class="disclaimer">{{ report.disclaimer }}</p>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import MarkdownIt from 'markdown-it'

const props = defineProps({
  report: { type: Object, default: null },
  text: { type: String, default: '' }
})

const md = new MarkdownIt({ html: false, linkify: false, breaks: true })

const html = computed(() => md.render(visibleMarkdown.value))

// 流式阶段裁掉尾部 JSON 块，报告到达后只渲染解析后的正文
const visibleMarkdown = computed(() => {
  if (props.report?.markdown) {
    return props.report.markdown
  }
  const raw = props.text || ''
  const fence = raw.lastIndexOf('```json')
  return fence >= 0 ? raw.slice(0, fence) : raw
})

const tone = computed(() => {
  const conclusion = props.report?.conclusion
  if (conclusion === 'PASS') {
    return 'pass'
  }
  return conclusion === 'REJECT' ? 'reject' : 'gray'
})

const REASON_TEXT = {
  BUDGET_EXCEEDED: '预算不足，主管研判未执行',
  SUPERVISOR_FAILED: '主管研判失败，已按已有材料整理',
  NUMERIC_MISMATCH: '数字校验未通过',
  PARTIAL_PERSPECTIVE: '部分视角缺失'
}

const degradeText = computed(() => {
  const reasons = props.report?.degradeReasons || []
  const text = reasons.map((reason) => REASON_TEXT[reason] || reason).join('；')
  return text || '报告为降级产物'
})

const prices = computed(() => {
  const range = props.report?.priceRange || {}
  return [
    { label: '保守', value: format(range.conservative) },
    { label: '稳健', value: format(range.balanced) },
    { label: '激进', value: format(range.aggressive) }
  ]
})

function format(value) {
  return value === null || value === undefined ? '-' : Number(value).toFixed(2)
}
</script>

<style scoped>
.conclusion {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: var(--fs-xs);
  font-weight: 600;
}

.conclusion.pass {
  color: #047857;
  background: rgba(5, 150, 105, 0.12);
}

.conclusion.gray {
  color: #b45309;
  background: rgba(217, 119, 6, 0.12);
}

.conclusion.reject {
  color: var(--color-accent-strong);
  background: var(--color-accent-soft);
}

.degrade {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
  font-size: var(--fs-xs);
  color: var(--color-accent-strong);
}

.degrade-tag {
  padding: 0 6px;
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
}

.report-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
  margin-bottom: var(--space-4);
}

.report-block p {
  margin-top: 4px;
  font-size: var(--fs-xs);
  color: var(--color-text-soft);
  line-height: 1.7;
}

.price-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-5);
}

.price-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-2);
}

.price {
  font-size: var(--fs-md);
  font-weight: 600;
}

.report-body {
  font-size: var(--fs-sm);
  color: var(--color-text-soft);
  line-height: 1.85;
}

.report-body :deep(h1),
.report-body :deep(h2),
.report-body :deep(h3) {
  margin: var(--space-4) 0 var(--space-2);
  font-size: var(--fs-md);
  color: var(--color-text);
}

.report-body :deep(ul) {
  padding-left: 18px;
}

.report-body :deep(strong) {
  color: var(--color-text);
}

.disclaimer {
  margin-top: var(--space-4);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
  font-size: 11px;
  color: var(--color-muted);
}

@media (max-width: 700px) {
  .report-meta,
  .price-grid {
    grid-template-columns: 1fr;
  }
}
</style>
