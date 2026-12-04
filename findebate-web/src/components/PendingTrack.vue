<template>
  <section class="panel track">
    <div class="section-head">
      <span class="section-title">Pipeline</span>
      <span class="pending-badge">PENDING</span>
    </div>
    <ol class="steps">
      <li v-for="step in steps" :key="step.code" class="step">
        <span class="node"></span>
        <div class="step-body">
          <span class="step-code mono">{{ step.code }}</span>
          <span class="step-name">{{ step.name }}</span>
        </div>
      </li>
    </ol>
  </section>
</template>

<script setup>
const steps = [
  { code: 'RESEARCH', name: '四视角并行研究' },
  { code: 'DEBATE', name: '分歧触发对抗辩论' },
  { code: 'SYNTHESIZE', name: '主管综合研判' },
  { code: 'REPORT', name: '结构化报告' }
]
</script>

<style scoped>
.steps {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin: 0;
  padding: 4px 0 0;
  list-style: none;
}

.step {
  position: relative;
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.step:not(:last-child)::after {
  content: '';
  position: absolute;
  left: 5px;
  top: 18px;
  bottom: -18px;
  width: 1px;
  background: var(--color-border-strong);
}

.node {
  flex-shrink: 0;
  width: 11px;
  height: 11px;
  margin-top: 4px;
  border: 1px solid var(--color-border-strong);
  border-radius: 50%;
  background: var(--color-surface);
}

.step-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.step-code {
  font-size: 12px;
  color: var(--color-text-soft);
  letter-spacing: 0.04em;
}

.step-name {
  font-size: 12px;
  color: var(--color-muted);
}
</style>
