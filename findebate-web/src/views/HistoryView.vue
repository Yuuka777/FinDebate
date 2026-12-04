<template>
  <section class="panel reveal">
    <div class="section-head">
      <span class="section-title">任务列表</span>
      <span class="hint mono">{{ total }} 条</span>
    </div>

    <div class="filters">
      <el-select v-model="filters.companyCode" clearable placeholder="全部公司"
                 style="width: 240px" :loading="companiesLoading">
        <el-option v-for="item in companies" :key="item.code"
                   :label="`${item.code} ${item.name}`" :value="item.code" />
      </el-select>
      <el-input v-model="filters.taskName" clearable placeholder="任务名关键词" style="width: 200px"
                @keyup.enter="handleSearch" />
      <el-select v-model="filters.status" clearable placeholder="全部状态" style="width: 160px">
        <el-option v-for="item in statusOptions" :key="item.value"
                   :label="item.label" :value="item.value" />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" style="width: 100%">
      <el-table-column prop="id" label="任务号" width="75">
        <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="任务" min-width="200">
        <template #default="{ row }">
          <div class="task-cell">
            <span class="task-name">{{ row.taskName || '-' }}</span>
            <span class="hint mono task-company">{{ row.companyCode }} {{ row.companyName }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <TaskStatusTag :status="row.status" :status-name="row.statusName" />
        </template>
      </el-table-column>
      <el-table-column label="结论" width="75">
        <template #default="{ row }">{{ row.conclusionName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="tokenUsed" label="Token" width="80">
        <template #default="{ row }"><span class="mono">{{ row.tokenUsed }}</span></template>
      </el-table-column>
      <el-table-column label="创建时间" width="160">
        <template #default="{ row }"><span class="mono">{{ row.createTime }}</span></template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <div class="ops">
            <el-button link type="primary" @click="openTask(row.id)">查看</el-button>
            <el-button link type="danger" @click="removeTask(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination v-model:current-page="page" v-model:page-size="size" background
                     :total="total" :page-sizes="[10, 20, 50]"
                     layout="total, sizes, prev, pager, next" @change="loadTasks" />
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import { listCompanies } from '../api/company'
import { deleteTask, pageTasks } from '../api/analysis'
import TaskStatusTag from '../components/TaskStatusTag.vue'

const router = useRouter()

const statusOptions = [
  { value: 'CREATED', label: '已创建' },
  { value: 'RESEARCHING', label: '研究中' },
  { value: 'RESEARCHED', label: '研究完成' },
  { value: 'DEBATING', label: '辩论中' },
  { value: 'DEBATED', label: '辩论完成' },
  { value: 'SYNTHESIZING', label: '综合中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'FAILED', label: '已失败' }
]

const companies = ref([])
const companiesLoading = ref(false)
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const filters = reactive({ companyCode: '', taskName: '', status: '' })

async function loadCompanies() {
  companiesLoading.value = true
  try {
    companies.value = await listCompanies()
  } finally {
    companiesLoading.value = false
  }
}

async function loadTasks() {
  loading.value = true
  try {
    const data = await pageTasks({
      companyCode: filters.companyCode || undefined,
      taskName: filters.taskName || undefined,
      status: filters.status || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadTasks()
}

function handleReset() {
  filters.companyCode = ''
  filters.taskName = ''
  filters.status = ''
  page.value = 1
  loadTasks()
}

function openTask(id) {
  router.push({ path: `/tasks/${id}`, query: { from: 'history' } })
}

async function removeTask(row) {
  try {
    await ElMessageBox.confirm(`删除后不可恢复，确认删除「${row.taskName || row.id}」？`, '删除任务', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (error) {
    return
  }
  await deleteTask(row.id)
  ElMessage.success('任务已删除')
  if (rows.value.length === 1 && page.value > 1) {
    page.value -= 1
  }
  loadTasks()
}

onMounted(async () => {
  await loadCompanies()
  await loadTasks()
})
</script>

<style scoped>
.filters {
  display: flex;
  gap: var(--space-3);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-4);
}

.task-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.task-name {
  font-size: var(--fs-sm);
  color: var(--color-text);
}

.task-company {
  font-size: 11px;
}

.ops {
  display: flex;
  align-items: center;
  gap: 20px;
}
</style>
