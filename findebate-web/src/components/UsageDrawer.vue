<template>
  <el-drawer v-model="visible" title="Token 用量" size="440px">
    <div v-if="usage" class="usage">
      <div class="summary">
        <div class="item">
          <span class="hint">已用</span>
          <span class="mono value">{{ usage.totalTokens }}</span>
        </div>
        <div class="item">
          <span class="hint">预算</span>
          <span class="mono value">{{ usage.budget }}</span>
        </div>
        <div class="item">
          <span class="hint">调用</span>
          <span class="mono value">{{ usage.callCount }}</span>
        </div>
      </div>

      <el-table :data="usage.stages" size="small" class="table">
        <el-table-column prop="name" label="阶段" width="70" />
        <el-table-column prop="calls" label="次数" width="60" />
        <el-table-column prop="inputTokens" label="输入" />
        <el-table-column prop="outputTokens" label="输出" />
        <el-table-column prop="totalTokens" label="合计" />
      </el-table>

      <p v-if="!usage.stages.length" class="hint empty">暂无调用记录</p>
    </div>
    <p v-else class="hint empty">加载中</p>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { getUsage } from '../api/analysis'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  taskId: { type: [Number, String], default: null }
})
const emit = defineEmits(['update:modelValue'])

const usage = ref(null)
const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

watch(() => props.modelValue, async (open) => {
  if (open && props.taskId) {
    usage.value = await getUsage(props.taskId)
  }
})
</script>

<style scoped>
.summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-2);
}

.value {
  font-size: var(--fs-md);
  font-weight: 600;
}

.table {
  font-size: var(--fs-xs);
}

.empty {
  margin-top: var(--space-4);
}
</style>
