<template>
  <div class="page-container">
    <!-- ======= 管理员: 发送通知 ======= -->
    <div class="card" style="margin-bottom: 20px;" v-if="isAdmin">
      <div class="section-header clickable" @click="showSend = !showSend">
        <h3 class="section-title">发送通知</h3>
        <span class="toggle-text">{{ showSend ? '收起' : '展开' }}</span>
      </div>
      <el-collapse-transition>
        <div v-show="showSend">
          <el-form ref="sendFormRef" :model="sendForm" :rules="sendRules" label-width="90px" style="max-width:650px">
            <el-form-item label="标题" prop="title">
              <el-input v-model="sendForm.title" maxlength="100" show-word-limit />
            </el-form-item>
            <el-row :gutter="16">
              <el-col :span="8">
                <el-form-item label="类型" prop="type">
                  <el-select v-model="sendForm.type">
                    <el-option label="系统通知" value="SYSTEM" />
                    <el-option label="培训通知" value="COURSE" />
                    <el-option label="请假通知" value="LEAVE" />
                    <el-option label="考勤通知" value="ABSENCE" />
                    <el-option label="其他" value="OTHER" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="优先级">
                  <el-select v-model="sendForm.priority">
                    <el-option label="高" value="HIGH" />
                    <el-option label="普通" value="NORMAL" />
                    <el-option label="低" value="LOW" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="目标">
                  <el-select v-model="sendForm.targetType" @change="handleTargetChange">
                    <el-option label="全体" value="ALL" />
                    <el-option label="全体员工" value="EMPLOYEE" />
                    <el-option label="全体管理" value="ADMIN" />
                    <el-option label="单个员工" value="PERSONAL_EMPLOYEE" />
                    <el-option label="单个管理" value="PERSONAL_ADMIN" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <!-- 单个发送：用户名标签输入 -->
            <el-form-item v-if="isPersonalTarget" :label="sendForm.targetType === 'PERSONAL_EMPLOYEE' ? '员工工号' : '管理用户名'">
              <div class="tag-input-wrap">
                <div class="tag-list" v-if="targetUsers.length">
                  <el-tag v-for="(u, i) in targetUsers" :key="i" closable @close="targetUsers.splice(i, 1)" style="margin: 0 4px 4px 0">{{ u }}</el-tag>
                </div>
                <el-input v-model="targetInput" :placeholder="sendForm.targetType === 'PERSONAL_EMPLOYEE' ? '输入员工工号后按回车' : '输入管理用户名后按回车'" @keyup.enter="addTargetUser" style="width:260px" />
              </div>
            </el-form-item>
            <el-form-item label="内容" prop="content">
              <el-input v-model="sendForm.content" type="textarea" :rows="4" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="sending" @click="handleSend">发送通知</el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-collapse-transition>
    </div>

    <!-- ======= 通知列表（所有角色） ======= -->
    <div class="card">
      <div class="section-header">
        <h3 class="section-title">我的通知</h3>
        <div class="header-actions">
          <el-button size="small" type="danger" plain :disabled="!batchSelection.length" @click="handleBatchDelete">批量删除</el-button>
          <el-button size="small" @click="handleMarkAllRead">全部已读</el-button>
          <el-select v-model="filter.isRead" placeholder="阅读状态" clearable size="small" style="width:120px" @change="loadList">
            <el-option label="未读" :value="0" />
            <el-option label="已读" :value="1" />
          </el-select>
          <el-select v-model="filter.type" placeholder="类型" clearable size="small" style="width:120px" @change="loadList">
            <el-option label="系统通知" value="SYSTEM" />
            <el-option label="培训通知" value="COURSE" />
            <el-option label="请假通知" value="LEAVE" />
            <el-option label="考勤通知" value="ABSENCE" />
            <el-option label="其他" value="OTHER" />
          </el-select>
          <el-select v-model="sortMode" placeholder="排序" size="small" style="width:130px" @change="handleSortChange">
            <el-option label="最新优先" value="latest" />
            <el-option label="优先级排序" value="priority" />
          </el-select>
        </div>
      </div>

      <div class="notification-list" v-loading="loading">
        <div v-if="list.length === 0 && !loading" class="empty-tip">暂无通知</div>
        <div
          v-for="item in list"
          :key="item.id"
          class="notification-item"
          :class="{ unread: !item.isRead }"
        >
          <el-checkbox v-model="item._checked" class="notif-checkbox" @click.stop />
          <div class="notif-left" @click="markRead(item)">
            <span class="notif-dot" v-if="!item.isRead"></span>
            <div class="notif-content">
              <div class="notif-header">
                <el-tag :type="priorityTag(item.priority)" size="small" v-if="item.priority === 'HIGH'">紧急</el-tag>
                <el-tag size="small" type="info">{{ notifTypeLabel(item.type) }}</el-tag>
                <span class="notif-title">{{ item.title }}</span>
              </div>
              <p class="notif-body">{{ item.content }}</p>
              <div class="notif-meta">
                <span>{{ item.senderName || '系统' }}</span>
                <span>{{ formatTime(item.createTime) }}</span>
              </div>
            </div>
          </div>
          <el-button link type="danger" @click.stop="handleDeleteOne(item.id)">删除</el-button>
        </div>
      </div>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="loadList"
          @current-change="loadList"
        />
      </div>
    </div>

    <!-- ======= 管理员: 通知管理面板 ======= -->
    <div class="card" style="margin-top: 20px;" v-if="isAdmin">
      <div class="section-header clickable" @click="showManage = !showManage">
        <h3 class="section-title">通知管理</h3>
        <span class="toggle-text">{{ showManage ? '收起' : '展开' }}</span>
      </div>
      <el-collapse-transition>
        <div v-show="showManage">
          <div class="header-actions" style="margin-bottom: 12px">
            <el-button size="small" type="danger" plain :disabled="!adminBatchSelection.length" @click="handleAdminBatchDelete">批量删除</el-button>
            <el-select v-model="adminFilter.type" placeholder="类型" clearable size="small" style="width:120px" @change="loadAdminSent">
              <el-option label="系统通知" value="SYSTEM" />
              <el-option label="培训通知" value="COURSE" />
              <el-option label="请假通知" value="LEAVE" />
              <el-option label="考勤通知" value="ABSENCE" />
              <el-option label="其他" value="OTHER" />
            </el-select>
            <el-select v-model="adminFilter.targetType" placeholder="目标" clearable size="small" style="width:120px" @change="loadAdminSent">
              <el-option label="全体" value="ALL" />
              <el-option label="全体员工" value="EMPLOYEE" />
              <el-option label="全体管理" value="ADMIN" />
              <el-option label="个人" value="PERSONAL" />
            </el-select>
          </div>
          <el-table ref="adminTableRef" :data="adminSentList" stripe border style="width:100%" @selection-change="val => adminSelection = val" @sort-change="handleAdminSortChange">
            <el-table-column type="selection" width="45" />
            <el-table-column prop="id" label="ID" width="60" sortable="custom" />
            <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip sortable="custom" />
            <el-table-column prop="type" label="类型" width="100" sortable="custom">
              <template #default="{ row }">{{ notifTypeLabel(row.type) }}</template>
            </el-table-column>
            <el-table-column prop="targetType" label="目标" width="100" sortable="custom" />
            <el-table-column prop="priority" label="优先级" width="80" sortable="custom" />
            <el-table-column prop="senderName" label="发送者" width="100">
              <template #default="{ row }">{{ row.senderName || '系统' }}</template>
            </el-table-column>
            <el-table-column prop="createTime" label="创建时间" width="170" sortable="custom">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="80" fixed="right">
              <template #default="{ row }">
                <el-button link type="danger" @click="handleAdminDeleteOne(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="adminPageNum"
              v-model:page-size="adminPageSize"
              :page-sizes="[10, 20, 50]"
              :total="adminTotal"
              layout="total, sizes, prev, pager, next"
              background
              @size-change="loadAdminSent"
              @current-change="loadAdminSent"
            />
          </div>
        </div>
      </el-collapse-transition>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, inject } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const refreshUnread = inject('refreshUnread', () => {})

const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))
const isAdmin = computed(() => ['ADMIN', 'SUPER_ADMIN'].includes(user.value.role))

function priorityTag(p) {
  return { HIGH: 'danger', NORMAL: '', LOW: 'info' }[p] || ''
}
function notifTypeLabel(t) {
  return { SYSTEM: '系统通知', COURSE: '培训通知', LEAVE: '请假通知', ABSENCE: '考勤通知', OTHER: '其他' }[t] || t
}
function formatTime(t) {
  if (!t) return ''
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

// ===== 发送通知 (ADMIN) =====
const showSend = ref(false)
const sending = ref(false)
const sendFormRef = ref(null)
const sendForm = reactive({ title: '', type: 'SYSTEM', priority: 'NORMAL', targetType: 'ALL', content: '' })
const sendRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
  content: [{ required: true, message: '请输入内容', trigger: 'blur' }],
}
const targetUsers = ref([])
const targetInput = ref('')
const isPersonalTarget = computed(() => ['PERSONAL_EMPLOYEE', 'PERSONAL_ADMIN'].includes(sendForm.targetType))

function handleTargetChange() {
  targetUsers.value = []
  targetInput.value = ''
}
function addTargetUser() {
  const val = targetInput.value.trim()
  if (!val) return
  if (targetUsers.value.includes(val)) {
    ElMessage.warning('已添加该用户')
    targetInput.value = ''
    return
  }
  targetUsers.value.push(val)
  targetInput.value = ''
}

async function handleSend() {
  await sendFormRef.value?.validate()
  if (isPersonalTarget.value && targetUsers.value.length === 0) {
    ElMessage.warning('请至少添加一个目标用户')
    return
  }
  sending.value = true
  try {
    if (isPersonalTarget.value) {
      const targetRole = sendForm.targetType === 'PERSONAL_EMPLOYEE' ? 'EMPLOYEE' : 'ADMIN'
      let successCount = 0
      let failMessages = []
      for (const username of targetUsers.value) {
        const res = await request.post('/api/notification/send', {
          title: sendForm.title,
          type: sendForm.type,
          priority: sendForm.priority,
          targetType: 'PERSONAL',
          targetRole,
          targetUsername: username,
          content: sendForm.content,
        })
        if (res.code === 200) {
          successCount++
        } else {
          failMessages.push(`${username}: ${res.msg}`)
        }
      }
      if (failMessages.length) {
        ElMessage.warning(`成功${successCount}条，失败${failMessages.length}条：${failMessages.join('；')}`)
      } else {
        ElMessage.success(`已成功发送${successCount}条通知`)
      }
    } else {
      const res = await request.post('/api/notification/send', { ...sendForm })
      if (res.code === 200) {
        ElMessage.success('发送成功')
      } else {
        ElMessage.error(res.msg || '发送失败')
        return
      }
    }
    Object.assign(sendForm, { title: '', type: 'SYSTEM', priority: 'NORMAL', targetType: 'ALL', content: '' })
    sendFormRef.value?.resetFields()
    targetUsers.value = []
    targetInput.value = ''
    showSend.value = false
    loadList()
    if (isAdmin.value) loadAdminSent()
  } catch (e) {
    ElMessage.error('发送失败，请稍后重试')
  } finally {
    sending.value = false
  }
}

// ===== 通知列表 =====
const filter = reactive({ isRead: null, type: '' })
const sortMode = ref('latest')
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

const batchSelection = computed(() => list.value.filter(i => i._checked))

function buildSortParams() {
  if (sortMode.value === 'priority') {
    return { sortBy: 'priority', sortOrder: 'asc' }
  }
  return { sortBy: 'createTime', sortOrder: 'desc' }
}

async function loadList() {
  loading.value = true
  try {
    const url = isAdmin.value ? '/api/notification/page' : '/api/notification/my-page'
    const sort = buildSortParams()
    const params = { pageNum: pageNum.value, pageSize: pageSize.value, ...sort }
    if (filter.isRead !== null && filter.isRead !== '') params.isRead = filter.isRead
    if (filter.type) params.type = filter.type
    const res = await request.get(url, { params })
    if (res.code === 200) {
      list.value = (res.data?.list || []).map(i => ({ ...i, _checked: false }))
      total.value = res.data?.total || 0
    } else {
      ElMessage.error(res.msg || '加载通知列表失败')
    }
  } catch (e) {
    ElMessage.error('加载通知列表失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

function handleSortChange() {
  pageNum.value = 1
  loadList()
}

async function markRead(item) {
  if (item.isRead) return
  try {
    const res = await request.put(`/api/notification/mark-read/${item.id}`)
    if (res.code === 200) {
      item.isRead = 1
      refreshUnread()
      if (filter.isRead === 0) loadList()
    } else {
      ElMessage.error(res.msg || '标记已读失败')
    }
  } catch (e) {
    ElMessage.error('标记已读失败，请稍后重试')
  }
}

async function handleMarkAllRead() {
  try {
    const res = await request.put('/api/notification/mark-all-read')
    if (res.code === 200) {
      ElMessage.success('全部标记为已读')
      refreshUnread()
      loadList()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    ElMessage.error('标记全部已读失败，请稍后重试')
  }
}

async function handleDeleteOne(id) {
  await ElMessageBox.confirm('确认删除该通知？', '提示', { type: 'warning' })
  try {
    const res = await request.delete('/api/notification/batch', { data: { ids: [id] } })
    if (res.code === 200) {
      ElMessage.success('已删除')
      refreshUnread()
      loadList()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch (e) {
    ElMessage.error('删除失败，请稍后重试')
  }
}

async function handleBatchDelete() {
  const ids = batchSelection.value.map(i => i.id)
  if (!ids.length) return
  await ElMessageBox.confirm(`确认删除选中的 ${ids.length} 条通知？`, '提示', { type: 'warning' })
  try {
    const res = await request.delete('/api/notification/batch', { data: { ids } })
    if (res.code === 200) {
      ElMessage.success('批量删除成功')
      refreshUnread()
      loadList()
    } else {
      ElMessage.error(res.msg || '批量删除失败')
    }
  } catch (e) {
    ElMessage.error('批量删除失败，请稍后重试')
  }
}

// ===== 管理员通知管理面板 =====
const showManage = ref(true)
const adminFilter = reactive({ type: '', targetType: '' })
const adminSentList = ref([])
const adminTotal = ref(0)
const adminPageNum = ref(1)
const adminPageSize = ref(10)
const adminTableRef = ref(null)
const adminSelection = ref([])

const adminBatchSelection = computed(() => adminSelection.value)
const adminSortBy = ref('')
const adminSortOrder = ref('')

function handleAdminSortChange({ prop, order }) {
  adminSortBy.value = order ? prop : ''
  adminSortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  adminPageNum.value = 1
  loadAdminSent()
}

async function loadAdminSent() {
  try {
    const params = { pageNum: adminPageNum.value, pageSize: adminPageSize.value }
    if (adminFilter.type) params.type = adminFilter.type
    if (adminFilter.targetType) params.targetType = adminFilter.targetType
    if (adminSortBy.value) { params.sortBy = adminSortBy.value; params.sortOrder = adminSortOrder.value }
    const res = await request.get('/api/notification/admin-sent', { params })
    if (res.code === 200) {
      adminSentList.value = res.data?.list || []
      adminTotal.value = res.data?.total || 0
    }
  } catch (e) { /* ignore */ }
}

async function handleAdminDeleteOne(id) {
  await ElMessageBox.confirm('确认删除该通知？删除后所有用户都将无法看到此通知。', '提示', { type: 'warning' })
  try {
    const res = await request.delete('/api/notification/admin-batch', { data: { ids: [id] } })
    if (res.code === 200) {
      ElMessage.success('已删除')
      refreshUnread()
      loadAdminSent()
      loadList()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch (e) {
    ElMessage.error('删除失败，请稍后重试')
  }
}

async function handleAdminBatchDelete() {
  const ids = adminSelection.value.map(i => i.id)
  if (!ids.length) return
  await ElMessageBox.confirm(`确认删除选中的 ${ids.length} 条通知？删除后所有用户都将无法看到。`, '提示', { type: 'warning' })
  try {
    const res = await request.delete('/api/notification/admin-batch', { data: { ids } })
    if (res.code === 200) {
      ElMessage.success('批量删除成功')
      refreshUnread()
      loadAdminSent()
      loadList()
    } else {
      ElMessage.error(res.msg || '批量删除失败')
    }
  } catch (e) {
    ElMessage.error('批量删除失败，请稍后重试')
  }
}

onMounted(() => {
  loadList()
  if (isAdmin.value) loadAdminSent()
})
</script>

<style scoped>
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.section-header.clickable {
  cursor: pointer;
  user-select: none;
}
.section-header.clickable:hover {
  opacity: 0.8;
}
.toggle-text {
  font-size: 13px;
  color: #5B4CE0;
}
.section-title {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.tag-input-wrap {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.tag-list {
  display: flex;
  flex-wrap: wrap;
}
.notification-list {
  min-height: 120px;
}
.empty-tip {
  text-align: center;
  padding: 40px 0;
  color: #999;
}
.notification-item {
  display: flex;
  align-items: flex-start;
  padding: 14px 16px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  transition: background 0.15s;
  border-radius: 8px;
  gap: 10px;
}
.notification-item:hover {
  background: #f9f8ff;
}
.notification-item.unread {
  background: #fafaff;
}
.notif-checkbox {
  flex-shrink: 0;
  margin-top: 4px;
}
.notif-left {
  display: flex;
  gap: 10px;
  flex: 1;
  min-width: 0;
}
.notif-dot {
  width: 8px;
  height: 8px;
  background: #5B4CE0;
  border-radius: 50%;
  flex-shrink: 0;
  margin-top: 7px;
}
.notif-content {
  flex: 1;
  min-width: 0;
}
.notif-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.notif-title {
  font-weight: 600;
  font-size: 14px;
  color: #1a1a2e;
}
.notif-body {
  font-size: 13px;
  color: #666;
  line-height: 1.5;
  margin: 0 0 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.notif-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: #aaa;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
