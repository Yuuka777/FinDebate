<template>
  <el-drawer v-model="visible" title="会话" size="360px" append-to-body>
    <div class="list">
      <button
        v-for="item in sessions"
        :key="item.id"
        class="item"
        :class="{ on: item.id === currentSessionId }"
        @click="choose(item)"
      >
        <span class="main">
          <span class="title">{{ item.title || '新对话' }}</span>
          <span class="meta mono">{{ item.messageCount }} 条 · {{ format(item.tokenUsed) }} tokens</span>
        </span>
        <span class="del" title="删除会话" @click.stop="remove(item)">×</span>
      </button>
      <p v-if="!sessions.length" class="empty">还没有会话</p>
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteChatSession, listChatSessions } from '../api/chat'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  currentSessionId: { type: [Number, String], default: null }
})
const emit = defineEmits(['update:modelValue', 'select', 'deleted'])

const sessions = ref([])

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
  sessions.value = await listChatSessions()
}

function choose(item) {
  emit('select', item.id)
  visible.value = false
}

async function remove(item) {
  try {
    await ElMessageBox.confirm(`删除后不可恢复，确认删除「${item.title || item.id}」？`, '删除会话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (error) {
    return
  }
  await deleteChatSession(item.id)
  ElMessage.success('会话已删除')
  await load()
  emit('deleted', item.id)
}

function format(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}
</script>

<style scoped>
.list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-surface);
  text-align: left;
  cursor: pointer;
  transition: border-color var(--dur-fast) var(--ease-out), background var(--dur-fast) var(--ease-out);
}

.item:hover {
  border-color: var(--color-accent);
}

.item.on {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
}

.main {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  gap: 3px;
}

.title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--color-text);
}

.meta {
  font-size: 11px;
  color: var(--color-muted);
}

.del {
  flex: none;
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-muted);
  font-size: 15px;
  line-height: 1;
  cursor: pointer;
}

.del:hover {
  color: var(--color-accent);
  background: rgba(220, 38, 38, 0.08);
}

.empty {
  padding: 20px 0;
  text-align: center;
  font-size: 12px;
  color: var(--color-muted);
}
</style>
