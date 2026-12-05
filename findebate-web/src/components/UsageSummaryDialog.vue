<template>
  <el-dialog v-model="visible" width="720px" top="5vh" append-to-body :show-close="false"
             class="usage-dialog">
    <template #header>
      <div class="head">
        <div class="head-text">
          <h2>Token 用量</h2>
          <p>所有任务的模型调用汇总，数据来自调用台账</p>
        </div>
        <div class="seg" role="group" aria-label="时间范围">
          <button v-for="option in [7, 14, 30]" :key="option" class="seg-item"
                  :class="{ on: days === option }" @click="changeDays(option)">
            {{ option }} 天
          </button>
        </div>
        <button class="close" aria-label="关闭" @click="visible = false">×</button>
      </div>
    </template>

    <div v-if="summary" class="body">
      <div class="cards">
        <div class="card">
          <span class="card-label">总 Token</span>
          <span class="card-value mono">{{ format(summary.totalTokens) }}</span>
          <span class="card-foot">{{ format(summary.inputTokens) }} 输入 · {{ format(summary.outputTokens) }} 输出</span>
        </div>
        <div class="card">
          <span class="card-label">调用次数</span>
          <span class="card-value mono">{{ format(summary.callCount) }}</span>
          <span class="card-foot">含工具续写请求</span>
        </div>
        <div class="card">
          <span class="card-label">任务数</span>
          <span class="card-value mono">{{ format(summary.taskCount) }}</span>
          <span class="card-foot">有调用记录的任务</span>
        </div>
      </div>

      <section class="block">
        <div class="block-head">
          <span class="block-title">每日消耗</span>
          <span class="hint">近 {{ days }} 天</span>
        </div>
        <div v-if="summary.daily.length" class="chart">
          <div v-for="item in summary.daily" :key="item.date" class="col"
               :title="`${item.date}：${format(item.totalTokens)} tokens / ${item.calls} 次调用`">
            <span class="col-val mono">{{ short(item.totalTokens) }}</span>
            <div class="col-bar" :style="{ height: barHeight(item.totalTokens) }"></div>
            <span class="col-label mono">{{ item.date.slice(5) }}</span>
          </div>
        </div>
        <p v-else class="empty">所选区间内没有调用记录</p>
      </section>

      <section class="block">
        <div class="block-head">
          <span class="block-title">分阶段</span>
        </div>
        <div class="table">
          <div class="row head-row">
            <span>阶段</span><span>次数</span><span>输入</span><span>输出</span><span>合计</span>
          </div>
          <div v-for="item in summary.stages" :key="item.stage" class="row">
            <span class="stage-name">{{ item.name }}</span>
            <span class="mono">{{ item.calls }}</span>
            <span class="mono">{{ format(item.inputTokens) }}</span>
            <span class="mono">{{ format(item.outputTokens) }}</span>
            <span class="mono strong">{{ format(item.totalTokens) }}</span>
          </div>
        </div>
      </section>

      <section class="block">
        <div class="block-head">
          <span class="block-title">消耗最高的任务</span>
          <span class="hint">Top 5</span>
        </div>
        <ul class="top-list">
          <li v-for="item in summary.topTasks" :key="item.taskId" class="top-item">
            <span class="top-name" :title="item.taskName">{{ item.taskName || `任务${item.taskId}` }}</span>
            <span class="top-company">{{ item.companyName }}</span>
            <span class="top-token mono">{{ format(item.totalTokens) }}</span>
          </li>
        </ul>
        <p v-if="!summary.topTasks.length" class="empty">暂无数据</p>
      </section>
    </div>

    <p v-else class="empty">加载中</p>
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

function changeDays(value) {
  days.value = value
  load()
}

async function load() {
  summary.value = await getUsageSummary(days.value)
}

function format(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}

function short(value) {
  if (value >= 10000) {
    return `${(value / 1000).toFixed(0)}k`
  }
  return format(value)
}

function barHeight(value) {
  const max = Math.max(...summary.value.daily.map((item) => item.totalTokens), 1)
  return `${Math.max((value / max) * 100, 3)}%`
}
</script>

<style>
/* el-dialog 会挂到 body，背景与圆角需要非 scoped 样式 */
.usage-dialog.el-dialog {
  padding: 0;
  border-radius: 14px;
  background: var(--color-surface);
  overflow: hidden;
}

.usage-dialog .el-dialog__header {
  margin: 0;
  padding: 20px 24px 16px;
  border-bottom: 1px solid var(--color-border);
}

.usage-dialog .el-dialog__body {
  padding: 20px 24px 24px;
  max-height: 78vh;
  overflow-y: auto;
}
</style>

<style scoped>
.head {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
}

.head-text {
  flex: 1;
}

.head-text h2 {
  margin: 0 0 4px;
  font-size: 19px;
  font-weight: 600;
  color: var(--color-text);
}

.head-text p {
  margin: 0;
  font-size: var(--fs-xs);
  color: var(--color-muted);
}

.seg {
  display: flex;
  padding: 2px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface-2);
}

.seg-item {
  padding: 4px 12px;
  border: none;
  border-radius: 999px;
  background: transparent;
  font-size: 12px;
  color: var(--color-muted);
  cursor: pointer;
}

.seg-item.on {
  background: var(--color-surface);
  color: var(--color-accent);
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}

.close {
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: transparent;
  font-size: 18px;
  line-height: 1;
  color: var(--color-muted);
  cursor: pointer;
}

.close:hover {
  background: var(--color-surface-2);
  color: var(--color-text);
}

.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 20px;
}

.card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-surface-2);
}

.card-label {
  font-size: 12px;
  color: var(--color-muted);
}

.card-value {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.1;
  color: var(--color-text);
}

.card-foot {
  font-size: 11px;
  color: var(--color-muted);
}

.block {
  margin-bottom: 18px;
}

.block-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 10px;
}

.block-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text);
}

.chart {
  display: flex;
  align-items: flex-end;
  gap: 14px;
  height: 132px;
  padding: 6px 4px 0;
  border-bottom: 1px solid var(--color-border);
}

.col {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
  height: 100%;
  min-width: 0;
}

.col-val {
  font-size: 11px;
  color: var(--color-muted);
}

.col-bar {
  width: 22px;
  min-height: 3px;
  border-radius: 4px 4px 0 0;
  background: linear-gradient(180deg, var(--color-accent) 0%, var(--color-accent-strong) 100%);
  opacity: 0.9;
  transition: opacity var(--dur-fast) var(--ease-out);
}

.col:hover .col-bar {
  opacity: 1;
}

.col-label {
  font-size: 11px;
  color: var(--color-muted);
}

.table {
  border: 1px solid var(--color-border);
  border-radius: 8px;
  overflow: hidden;
}

.row {
  display: grid;
  grid-template-columns: 90px 60px 1fr 1fr 1fr;
  gap: 8px;
  padding: 9px 14px;
  font-size: 13px;
  color: var(--color-text-soft);
}

.row + .row {
  border-top: 1px solid var(--color-border);
}

.head-row {
  background: var(--color-surface-2);
  font-size: 12px;
  color: var(--color-muted);
}

.stage-name {
  color: var(--color-text);
}

.strong {
  color: var(--color-accent-strong);
  font-weight: 600;
}

.top-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.top-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid var(--color-border);
}

.top-item:last-child {
  border-bottom: none;
}

.top-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--color-text);
}

.top-company {
  font-size: 12px;
  color: var(--color-muted);
}

.top-token {
  font-size: 13px;
  color: var(--color-accent-strong);
  font-weight: 600;
}

.empty {
  padding: 16px 0;
  font-size: 13px;
  color: var(--color-muted);
}
</style>
