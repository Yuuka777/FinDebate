<template>
  <div class="work-grid">
    <div class="col-main">
      <section class="panel reveal">
        <div class="section-head">
          <span class="section-title">选择标的</span>
          <span v-if="selectedCompany" class="hint mono">{{ selectedCompany.asOf }}</span>
        </div>

        <div class="picker">
          <el-select v-model="companyCode" filterable clearable placeholder="输入代码或名称搜索"
                     style="width: 320px" :loading="companiesLoading" :disabled="streaming">
            <el-option v-for="item in companies" :key="item.code"
                       :label="`${item.code} ${item.name}`" :value="item.code">
              <div class="option">
                <span>{{ item.code }} {{ item.name }}</span>
                <span class="hint">{{ item.industry }}</span>
              </div>
            </el-option>
          </el-select>
          <el-button type="primary" :loading="creating"
                     :disabled="!companyCode || !taskName.trim() || streaming" @click="handleCreate">
            创建任务
          </el-button>
        </div>

        <div v-if="selectedCompany" class="company-line">
          <span class="company-name">{{ selectedCompany.name }}</span>
          <span class="mono company-code">{{ selectedCompany.code }}</span>
          <span class="hint">{{ selectedCompany.industry }}</span>
        </div>

        <div v-if="selectedCompany" class="name-row">
          <span class="hint name-label">任务名</span>
          <el-input v-model="taskName" maxlength="128" show-word-limit :disabled="streaming"
                    placeholder="默认使用代码与公司名，可自行修改" />
        </div>
      </section>

      <section v-if="task" class="panel reveal">
        <div class="section-head">
          <span class="section-title">任务状态</span>
          <TaskStatusTag :status="task.status" :status-name="task.statusName" />
        </div>

        <div class="task-meta">
          <div class="meta meta-wide">
            <span class="hint">任务名</span>
            <span class="task-name-line">
              <span>{{ task.taskName || '-' }}</span>
              <button class="edit-name" title="重命名任务" @click="renameTask">
                <svg viewBox="0 0 16 16" width="13" height="13" fill="none" stroke="currentColor"
                     stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M11.5 2.5l2 2L5.5 12.5H3.5v-2L11.5 2.5z" />
                </svg>
              </button>
            </span>
          </div>
          <div class="meta">
            <span class="hint">任务号</span>
            <span class="mono">{{ task.id }}</span>
          </div>
          <div class="meta">
            <span class="hint">公司</span>
            <span>{{ task.companyName }}</span>
          </div>
          <div class="meta">
            <span class="hint">创建时间</span>
            <span class="mono">{{ task.createTime || '-' }}</span>
          </div>
          <div class="meta">
            <span class="hint">Token</span>
            <span class="mono">{{ task.tokenUsed ?? 0 }} / 200000</span>
          </div>
          <div class="meta">
            <span class="hint">结论</span>
            <span>{{ task.conclusionName || '未生成' }}</span>
          </div>
          <div class="meta">
            <span class="hint">降级</span>
            <span>{{ task.degraded ? '是' : '否' }}</span>
          </div>
        </div>

        <el-progress class="progress" :percentage="task.progress ?? 0" :status="progressStatus" />

        <el-alert v-if="task.errorCode" class="error" type="error" :closable="false"
                  :title="`${task.errorCode}：${task.errorMsg || ''}`" />

        <div class="actions">
          <el-button type="primary" :loading="streaming" :disabled="!task || streaming" @click="startRun">
            {{ streaming ? '分析中' : '启动分析' }}
          </el-button>
          <el-button v-if="streaming" @click="stopRun">停止</el-button>
          <el-button :disabled="streaming" :loading="refreshing" @click="loadTask(task.id)">刷新状态</el-button>
          <el-button @click="usageOpen = true">用量</el-button>
          <el-popover placement="bottom-end" :width="300" trigger="click">
            <template #reference>
              <el-button :disabled="streaming">生成设置</el-button>
            </template>
            <div class="gen-panel">
              <div class="gen-row">
                <span class="gen-label">思考模式</span>
                <el-switch :model-value="gen.state.thinking" @update:model-value="gen.setThinking" />
              </div>
              <div class="gen-row">
                <span class="gen-label">输出上限</span>
                <el-radio-group :model-value="gen.state.level" size="small"
                                @update:model-value="gen.setLevel">
                  <el-radio-button v-for="item in OUTPUT_LEVELS" :key="item.value" :label="item.value">
                    {{ item.label }}
                  </el-radio-button>
                </el-radio-group>
              </div>
              <p class="gen-tip">视角 / 辩论 / 主管：{{ levelHint(gen.state, 'analysis') }}</p>
              <p class="gen-tip">开启思考会明显增加耗时与 Token 消耗，输出上限自动翻倍；精简档不支持思考。</p>
            </div>
          </el-popover>
          <el-button :disabled="!report" @click="goChat">去对话</el-button>
        </div>
      </section>

      <section v-else class="panel reveal empty">
        <p class="hint">还没有任务，先在上方选择公司并创建。</p>
      </section>

      <section v-if="task" class="panel reveal">
        <div class="section-head">
          <span class="section-title">四视角研究</span>
          <span class="hint">{{ streaming ? '并行执行中，完成一个显示一个' : '可整体启动，也可单独试跑' }}</span>
        </div>

        <p v-if="trialCount > 0 && task.status === 'CREATED'" class="trial-hint">
          已试跑 {{ trialCount }} 个视角，结果已保存，但不会推进任务进度。
        </p>

        <div class="perspective-grid">
          <article v-for="item in perspectiveOptions" :key="item.code" class="pcard"
                   :class="{ done: results[item.code] }">
            <header class="pcard-head">
              <div>
                <div class="pcard-name">{{ item.name }}</div>
                <div class="pcard-code mono">{{ item.code }}</div>
              </div>
              <span class="pcard-state" :class="stateTone(item.code)">{{ stateText(item.code) }}</span>
            </header>

            <div v-if="isPending(item.code)" class="pcard-loading pending-surface"></div>

            <template v-else-if="results[item.code] && results[item.code].failed">
              <p class="pcard-failed">执行失败：{{ results[item.code].note || '未知原因' }}</p>
              <div class="pcard-foot">
                <el-button link type="primary" :disabled="streaming" @click="runOne(item.code)">重试</el-button>
              </div>
            </template>

            <template v-else-if="results[item.code]">
              <div class="pcard-score">
                <span class="score mono">{{ Number(results[item.code].score).toFixed(1) }}</span>
                <span class="hint">/ 5.0</span>
              </div>
              <p v-if="results[item.code].claim" class="pcard-claim">{{ results[item.code].claim }}</p>
              <ul class="pcard-args">
                <li v-for="(argument, index) in results[item.code].arguments" :key="index">{{ argument }}</li>
              </ul>
              <p class="pcard-blind">盲点：{{ results[item.code].blindSpot }}</p>
              <footer class="pcard-foot">
                <span class="mono">
                  {{ results[item.code].tokenUsed }} tokens<span v-if="results[item.code].elapsedMs"> ·
                    {{ (results[item.code].elapsedMs / 1000).toFixed(1) }}s</span>
                </span>
                <el-button link type="primary" :disabled="streaming" @click="runOne(item.code)">重跑</el-button>
              </footer>
            </template>

            <template v-else>
              <p class="pcard-question">{{ item.question }}</p>
              <div class="pcard-foot">
                <el-button size="small" :disabled="streaming" @click="runOne(item.code)">试跑</el-button>
              </div>
            </template>
          </article>
        </div>
      </section>

      <section v-if="debate" class="panel reveal">
        <div class="section-head">
          <span class="section-title">多空辩论</span>
          <span class="hint">{{ debate.triggerReason === 'SCORE_GAP' ? '分差触发' : '方向相反触发' }}</span>
        </div>

        <p class="debate-focus">{{ debate.focus }}</p>

        <div class="debate-grid">
          <div class="debate-side">
            <div class="debate-head">
              <span class="debate-tag bull">多方</span>
              <span class="debate-name">{{ debate.bullName || '看多' }}</span>
              <span v-if="debate.bullScore" class="mono hint">{{ Number(debate.bullScore).toFixed(1) }}</span>
            </div>
            <ul class="debate-args">
              <li v-for="(argument, index) in debate.bullArgs" :key="index">{{ argument }}</li>
            </ul>
          </div>
          <div class="debate-side">
            <div class="debate-head">
              <span class="debate-tag bear">空方</span>
              <span class="debate-name">{{ debate.bearName || '看空' }}</span>
              <span v-if="debate.bearScore" class="mono hint">{{ Number(debate.bearScore).toFixed(1) }}</span>
            </div>
            <ul class="debate-args">
              <li v-for="(argument, index) in debate.bearArgs" :key="index">{{ argument }}</li>
            </ul>
          </div>
        </div>
      </section>
    </div>

    <UsageDrawer v-if="task" v-model="usageOpen" :task-id="task.id" />

    <aside class="col-side">
      <PipelineTrack v-if="task" class="reveal" :status="task.status" :status-name="task.statusName"
                     :debate-triggered="Boolean(debate)" />
      <ReportPanel v-if="report || reportText" class="reveal" :report="report" :text="reportText" />
      <PendingPanel v-else class="reveal" title="综合报告" height="220px" />
    </aside>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCompanies } from '../api/company'
import { createTask, getDebate, getReport, getTask, listPerspectives, renameTask as renameTaskApi, runPerspective } from '../api/analysis'
import { useAnalysisStream } from '../composables/useAnalysisStream'
import { OUTPUT_LEVELS, levelHint, useGeneration } from '../composables/useGeneration'
import TaskStatusTag from '../components/TaskStatusTag.vue'
import PipelineTrack from '../components/PipelineTrack.vue'
import PendingPanel from '../components/PendingPanel.vue'
import ReportPanel from '../components/ReportPanel.vue'
import UsageDrawer from '../components/UsageDrawer.vue'

const perspectiveOptions = [
  { code: 'BUSINESS', name: '商业模式', question: '护城河是否成立，能否在三年内抵御竞争' },
  { code: 'VALUATION', name: '估值财务', question: '当前价格隐含的市盈率与现金流回报是否合理' },
  { code: 'RISK', name: '逆向风险', question: '最可能以何种方式失败，触发路径是什么' },
  { code: 'LONG_TERM', name: '长期确定性', question: '十年后行业格局如何，是否仍在牌桌上' }
]

const route = useRoute()
const router = useRouter()
const { streaming, start: startStream, stop: stopStream } = useAnalysisStream()
const gen = useGeneration('analysis')

const companies = ref([])
const companiesLoading = ref(false)
const companyCode = ref('')
const taskName = ref('')
const creating = ref(false)
const refreshing = ref(false)
const task = ref(null)
const running = reactive({})
const results = reactive({})
const debate = ref(null)
const report = ref(null)
const trialCount = computed(() => Object.values(results).filter(Boolean).length)
const reportText = ref('')
const usageOpen = ref(false)

const selectedCompany = computed(
  () => companies.value.find((item) => item.code === companyCode.value) || null
)

watch(companyCode, (code) => {
  const company = companies.value.find((item) => item.code === code)
  taskName.value = company ? `${company.code} ${company.name}` : ''
})

const progressStatus = computed(() => {
  if (!task.value) {
    return undefined
  }
  if (task.value.status === 'FAILED') {
    return 'exception'
  }
  return task.value.status === 'COMPLETED' ? 'success' : undefined
})

function isPending(code) {
  return streaming.value && !results[code]
}

function stateText(code) {
  if (running[code] || isPending(code)) {
    return '运行中'
  }
  if (results[code]?.failed) {
    return '失败'
  }
  return results[code] ? '已完成' : '未运行'
}

function stateTone(code) {
  if (running[code] || isPending(code)) {
    return 'active'
  }
  if (results[code]?.failed) {
    return 'fail'
  }
  return results[code] ? 'done' : 'idle'
}

async function loadCompanies() {
  companiesLoading.value = true
  try {
    companies.value = await listCompanies()
  } finally {
    companiesLoading.value = false
  }
}

async function loadTask(id) {
  if (!id) {
    return
  }
  refreshing.value = true
  try {
    task.value = await getTask(id)
    await loadSavedPerspectives(id)
    await loadSavedDebate(id)
    await loadSavedReport(id)
  } catch (error) {
    task.value = null
  } finally {
    refreshing.value = false
  }
}

async function loadSavedReport(id) {
  try {
    report.value = await getReport(id)
  } catch (error) {
    report.value = null
  }
}

async function loadSavedDebate(id) {
  const saved = await getDebate(id)
  if (saved?.triggered) {
    debate.value = saved
  }
}

async function loadSavedPerspectives(id) {
  const saved = await listPerspectives(id)
  saved.forEach((item) => {
    results[item.perspective] = item
  })
}

async function handleCreate() {
  creating.value = true
  try {
    const created = await createTask({ companyCode: companyCode.value, taskName: taskName.value.trim() })
    task.value = created
    ElMessage.success(`任务 ${created.id} 已创建`)
    router.replace(`/tasks/${created.id}`)
  } finally {
    creating.value = false
  }
}

async function startRun() {
  if (!task.value || streaming.value) {
    return
  }
  Object.keys(results).forEach((key) => delete results[key])
  debate.value = null
  report.value = null
  reportText.value = ''
  await startStream(task.value.id, { onEvent: handleEvent, options: gen.state })
}

async function renameTask() {
  let value
  try {
    const result = await ElMessageBox.prompt('输入新的任务名', '重命名任务', {
      inputValue: task.value.taskName,
      inputValidator: (input) => (input && input.trim() ? true : '任务名不能为空'),
      confirmButtonText: '确认',
      cancelButtonText: '取消'
    })
    value = result.value.trim()
  } catch (error) {
    return
  }
  const updated = await renameTaskApi(task.value.id, value)
  task.value = updated
  ElMessage.success('任务已重命名')
}

function goChat() {
  router.push({ path: '/chat', query: { report: task.value.id } })
}

function stopRun() {
  stopStream()
  ElMessage.info('已停止接收进度')
}

function handleEvent(eventName, payload) {
  const body = payload?.data
  if (!body) {
    return
  }
  if (eventName === 'stage') {
    task.value = { ...task.value, status: body.stage, statusName: body.stageName, progress: body.progress }
    return
  }
  if (eventName === 'perspective_done') {
    results[body.perspective] = body
    return
  }
  if (eventName === 'debate_start') {
    debate.value = {
      triggered: true,
      focus: body.focus,
      bullName: body.bullName,
      bullScore: body.bullScore,
      bearName: body.bearName,
      bearScore: body.bearScore,
      bullArgs: [],
      bearArgs: []
    }
    return
  }
  if (eventName === 'debate_args') {
    if (debate.value) {
      if (body.side === 'BULL') {
        debate.value.bullArgs = body.args
      } else {
        debate.value.bearArgs = body.args
      }
    }
    return
  }
  if (eventName === 'delta') {
    reportText.value += body.text || ''
    return
  }
  if (eventName === 'report') {
    report.value = body
    reportText.value = ''
    return
  }
  if (eventName === 'done') {
    loadTask(task.value.id)
    return
  }
  if (eventName === 'error') {
    ElMessage.error(body.message || '任务执行失败')
  }
}

async function runOne(code) {
  if (!task.value || streaming.value || running[code]) {
    return
  }
  running[code] = true
  try {
    results[code] = await runPerspective(task.value.id, code)
    await loadTask(task.value.id)
  } finally {
    running[code] = false
  }
}

onMounted(async () => {
  await loadCompanies()
  await loadTask(route.params.id)
})

watch(
  () => route.params.id,
  (id) => {
    Object.keys(results).forEach((key) => delete results[key])
    debate.value = null
    report.value = null
    reportText.value = ''
    loadTask(id)
  }
)
</script>

<style scoped>
.work-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: var(--space-5);
  max-width: 1280px;
}

.col-main,
.col-side {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.picker {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
}

.company-line {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  margin-top: var(--space-4);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
}

.company-name {
  font-size: var(--fs-md);
  font-weight: 600;
}

.company-code {
  color: var(--color-accent);
  font-size: var(--fs-sm);
}

.name-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.name-label {
  width: 44px;
  flex: none;
}

.name-row :deep(.el-input) {
  max-width: 420px;
}

.task-meta {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-4) var(--space-5);
}

.meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.meta-wide {
  grid-column: 1 / -1;
}

.task-name-line {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.edit-name {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), background var(--dur-fast) var(--ease-out);
}

.edit-name:hover {
  color: var(--color-accent);
  background: var(--color-accent-soft);
}

.meta .mono {
  font-size: var(--fs-sm);
}

.progress {
  margin-top: var(--space-5);
}

.error {
  margin-top: var(--space-3);
}

.empty {
  padding: var(--space-6) var(--space-5);
  text-align: center;
  border-style: dashed;
  background: transparent;
  box-shadow: none;
}

.perspective-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
}

.pcard {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  min-height: 176px;
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-2);
  transition: border-color var(--dur-fast) var(--ease-out);
}

.pcard.done {
  background: var(--color-surface);
  border-color: var(--color-border-strong);
}

.pcard-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.pcard-name {
  font-size: var(--fs-sm);
  font-weight: 600;
}

.pcard-code {
  font-size: 11px;
  color: var(--color-muted);
  letter-spacing: 0.06em;
}

.pcard-state {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
  white-space: nowrap;
}

.pcard-state.idle {
  color: var(--color-muted);
  background: var(--color-surface-3);
}

.pcard-state.active {
  color: #1d4ed8;
  background: rgba(37, 99, 235, 0.1);
}

.pcard-state.done {
  color: #047857;
  background: rgba(5, 150, 105, 0.12);
}

.pcard-state.fail {
  color: var(--color-accent-strong);
  background: var(--color-accent-soft);
}

.pcard-question {
  flex: 1;
  font-size: var(--fs-xs);
  color: var(--color-muted);
  line-height: 1.7;
}

.pcard-loading {
  flex: 1;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-sm);
}

.pcard-failed {
  flex: 1;
  font-size: var(--fs-xs);
  color: var(--color-accent-strong);
  line-height: 1.7;
}

.pcard-score {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.score {
  font-size: 30px;
  font-weight: 600;
  line-height: 1;
}

.trial-hint {
  margin-bottom: var(--space-3);
  padding: var(--space-2) var(--space-3);
  border-left: 2px solid var(--color-border-strong);
  font-size: var(--fs-xs);
  color: var(--color-muted);
}

.pcard-claim {
  padding-left: 8px;
  border-left: 2px solid var(--color-accent);
  font-size: var(--fs-sm);
  color: var(--color-text);
  line-height: 1.6;
}

.pcard-args {
  flex: 1;
  margin: 0;
  padding-left: 16px;
  font-size: var(--fs-xs);
  color: var(--color-text-soft);
  line-height: 1.7;
}

.pcard-args li + li {
  margin-top: 4px;
}

.pcard-blind {
  font-size: var(--fs-xs);
  color: var(--color-muted);
  line-height: 1.6;
}

.pcard-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  font-size: 11px;
  color: var(--color-muted);
}


.debate-focus {
  padding: var(--space-3) var(--space-4);
  margin-bottom: var(--space-4);
  background: var(--color-surface-2);
  border-left: 3px solid var(--color-accent);
  border-radius: var(--radius-sm);
  font-size: var(--fs-sm);
  color: var(--color-text);
  line-height: 1.7;
}

.debate-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
}

.debate-side {
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.debate-head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
}

.debate-tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 11px;
}

.debate-tag.bull {
  color: #047857;
  background: rgba(5, 150, 105, 0.12);
}

.debate-tag.bear {
  color: #b45309;
  background: rgba(217, 119, 6, 0.12);
}

.debate-name {
  font-size: var(--fs-sm);
  font-weight: 600;
}

.debate-args {
  margin: 0;
  padding-left: 16px;
  font-size: var(--fs-xs);
  color: var(--color-text-soft);
  line-height: 1.7;
}

.debate-args li + li {
  margin-top: 6px;
}

@media (max-width: 1100px) {
  .work-grid {
    grid-template-columns: 1fr;
  }

  .task-meta,
  .perspective-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .debate-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 700px) {
  .perspective-grid {
    grid-template-columns: 1fr;
  }
}
.gen-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.gen-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.gen-label {
  font-size: 13px;
  color: var(--color-text-soft);
}

.gen-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-muted);
}
</style>
