<template>
  <el-dialog v-model="visible" title="Token 用量" width="760px" top="6vh" append-to-body
               class="usage-dialog">
    <div class="toolbar">
      <el-radio-group v-model="days" size="small" @change="load">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="14">近 14 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
      </el-radio-group>
      <span class="hint">数据来自调用台账，含历史全部调用</span>
    </div>

    <div v-if="summary" class="body">
      <div class="summary">
        <div class="card">
          <span class="hint">总 Token</span>
          <span class="value mono">{{ format(summary.totalTokens) }}</span>
        </div>
        <div class="card">
          <span class="hint">调用次数</span>
          <span class="value mono">{{ format(summary.callCount) }}</span>
        </div>
        <div class="card">
          <span class="hint">任务数</span>
          <span class="value mono">{{ format(summary.taskCount) }}</span>
        </div>
      </div>

      <section class="block">
        <div class="block-head">
          <span class="block-title">每日消耗</span>
          <span class="hint mono">输入 {{ format(summary.inputTokens) }} / 输出 {{ format(summary.outputTokens) }}</span>
        </div>
        <div v-if="summary.daily.length" class="chart">
          <div v-for="item in summary.daily" :key="item.date" class="bar-item">
            <span class="bar-value mono">{{ format(item.totalTokens) }}</span>
            <div class="bar" :style="{ height: barHeight(item.totalTokens) }"></div>
            <span class="bar-label mono">{{ item.date.slice(5) }}</span>
          </div>
        </div>
        <p v-else class="hint empty">所选区间内没有调用记录</p>
      </section>

      <section class="block">
        <div class="block-head">
          <span class="block-title">分阶段</span>
        </div>
        <el-table :data="summary.stages" size="small">
          <el-table-column prop="name" label="阶段" width="90" />
          <el-table-column prop="calls" label="次数" width="80" />
          <el-table-column label="输入" min-width="90">
            <template #default="{ row }"><span class="mono">{{ format(row.inputTokens) }}</span></template>
          </el-table-column>
          <el-table-column label="输出" min-width="90">
            <template #default="{ row }"><span class="mono">{{ format(row.outputTokens) }}</span></template>
          </el-table-column>
          <el-table-column label="合计" min-width="100">
            <template #default="{ row }"><span class="mono">{{ format(row.totalTokens) }}</span></template>
          </el-table-column>
        </el-table>
      </section>

      <section class="block">
        <div class="block-head">
          <span class="block-title">消耗最高的任务</span>
        </div>
        <ul class="top-list">
          <li v-for="item in summary.topTasks" :key="item.taskId" class="top-item">
            <span class="top-name">{{ item.taskName || `任务${item.taskId}` }}</span>
            <span class="hint">{{ item.companyName }}</span>
            <span class="mono top-token">{{ format(item.totalTokens) }}</span>
          </li>
        </ul>
        <p v-if="!summary.topTasks.length" class="hint empty">暂无数据</p>
      </section>
    </div>

    <p v-else class="hint empty">加载中</p>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { getUsageSummary } from '../api/analysis'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const days = ref(7)
const summary = ref(null)

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

watch(() => props.modelValue, (open) => {
  if (open) {
    load()
  }
})

async function load() {
  summary.value = await getUsageSummary(days.value)
}

function format(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}

function barHeight(value) {
  const max = Math.max(...summary.value.daily.map((item) => item.totalTokens), 1)
  return `${Math.max((value / max) * 100, 2)}%`
}
</script>

<style>
/* el-dialog 会 teleport 到 body，背景需要非 scoped 样式兜底 */
.usage-dialog.el-dialog {
  background: var(--color-surface);
}
</style>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-2);
}

.value {
  font-size: 22px;
  font-weight: 600;
  color: var(--color-text);
}

.block {
  margin-bottom: var(--space-4);
}

.block-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: var(--space-2);
}

.block-title {
  font-size: var(--fs-sm);
  font-weight: 600;
}

.chart {
  display: flex;
  align-items: flex-end;
  gap: var(--space-2);
  height: 140px;
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--color-border);
}

.bar-item {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  height: 100%;
}

.bar {
  width: 60%;
  min-height: 2px;
  border-radius: 2px 2px 0 0;
  background: var(--color-accent);
  opacity: 0.85;
}

.bar-value {
  font-size: 10px;
  color: var(--color-muted);
}

.bar-label {
  font-size: 10px;
  color: var(--color-muted);
}

.top-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.top-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--color-border);
}

.top-name {
  flex: 1;
  font-size: var(--fs-sm);
  color: var(--color-text);
}

.top-token {
  font-size: var(--fs-sm);
  color: var(--color-accent-strong);
}

.empty {
  padding: var(--space-3) 0;
}
</style>
