<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="card search-bar">
      <el-row :gutter="16" align="middle">
        <el-col :span="4">
          <el-input v-model="query.username" placeholder="员工工号" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.employeeName" placeholder="员工姓名" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.courseNo" placeholder="课程编号" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.courseName" placeholder="课程名称" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="3">
          <el-select v-model="query.status" placeholder="状态" clearable>
            <el-option label="已报名" value="ENROLLED" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="已退课" value="DROPPED" />
          </el-select>
        </el-col>
        <el-col :span="5">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 表格 -->
    <div class="card" style="margin-top: 20px;">
      <div class="table-toolbar">
        <el-button type="primary" @click="openEnrollDialog">管理员选课</el-button>
      </div>

      <el-table :data="tableData" stripe @sort-change="handleSortChange" v-loading="loading" resizable>
        <el-table-column prop="id" label="ID" width="60" sortable="custom" />
        <el-table-column prop="employeeName" label="员工" width="100" sortable="custom" />
        <el-table-column prop="no" label="课程编号" width="120" />
        <el-table-column prop="name" label="课程名称" min-width="150" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="status" label="状态" width="90" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="成绩" width="80" align="center" sortable="custom">
          <template #default="{ row }">{{ row.score != null ? row.score : '-' }}</template>
        </el-table-column>
        <el-table-column label="选课时间" width="170" prop="enrollTime" sortable="custom">
          <template #default="{ row }">{{ formatTime(row.enrollTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'ENROLLED'" link type="primary" @click="openGrade(row)">录入成绩</el-button>
            <el-button v-if="row.status === 'ENROLLED'" link type="danger" @click="handleDrop(row)">退课</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <!-- 管理员选课对话框 -->
    <el-dialog v-model="showEnroll" title="管理员选课" width="440px" destroy-on-close>
      <el-form :model="enrollForm" label-width="90px">
        <el-form-item label="员工用户名">
          <el-input v-model="enrollForm.username" placeholder="输入员工用户名" />
        </el-form-item>
        <el-form-item label="课程编号">
          <el-input v-model="enrollForm.courseNo" placeholder="输入课程编号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEnroll = false">取消</el-button>
        <el-button type="primary" @click="handleAdminEnroll">确认选课</el-button>
      </template>
    </el-dialog>

    <!-- 录入成绩对话框 -->
    <el-dialog v-model="showGrade" title="录入成绩" width="400px" destroy-on-close>
      <el-form :model="gradeForm" label-width="80px">
        <el-form-item label="员工">
          <el-input :model-value="gradeForm.employeeName" disabled />
        </el-form-item>
        <el-form-item label="课程">
          <el-input :model-value="gradeForm.courseName" disabled />
        </el-form-item>
        <el-form-item label="成绩">
          <el-input-number v-model="gradeForm.score" :min="0" :max="100" :precision="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showGrade = false">取消</el-button>
        <el-button type="primary" @click="handleGrade">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}
function statusLabel(s) {
  return { ENROLLED: '已报名', COMPLETED: '已完成', DROPPED: '已退课' }[s] || s
}
function statusTag(s) {
  return { ENROLLED: 'primary', COMPLETED: 'success', DROPPED: 'danger' }[s] || 'info'
}

// ---- 查询 ----
const query = reactive({ username: '', employeeName: '', courseNo: '', courseName: '', status: '' })
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const sortBy = ref('')
const sortOrder = ref('')

async function load() {
  loading.value = true
  try {
    const res = await request.get('/api/course/enrollments/page', {
      params: {
        pageNum: pageNum.value, pageSize: pageSize.value,
        username: query.username || undefined,
        employeeName: query.employeeName || undefined,
        courseNo: query.courseNo || undefined,
        name: query.courseName || undefined,
        status: query.status || undefined,
        sortBy: sortBy.value || undefined,
        sortOrder: sortOrder.value || undefined,
      }
    })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    }
  } finally {
    loading.value = false
  }
}
function resetQuery() {
  Object.assign(query, { username: '', employeeName: '', courseNo: '', courseName: '', status: '' })
  sortBy.value = ''
  sortOrder.value = ''
  pageNum.value = 1
  load()
}
function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  load()
}

// ---- 管理员选课 ----
const showEnroll = ref(false)
const enrollForm = reactive({ username: '', courseNo: '' })

function openEnrollDialog() {
  enrollForm.username = ''
  enrollForm.courseNo = ''
  showEnroll.value = true
}
async function handleAdminEnroll() {
  if (!enrollForm.username || !enrollForm.courseNo) {
    ElMessage.warning('请填写员工用户名和课程编号')
    return
  }
  const res = await request.post('/api/course/admin-enroll', { username: enrollForm.username, courseNo: enrollForm.courseNo })
  if (res.code === 200) {
    ElMessage.success('选课成功')
    showEnroll.value = false
    load()
  } else {
    ElMessage.error(res.msg || '操作失败')
  }
}

// ---- 退课 ----
async function handleDrop(row) {
  await ElMessageBox.confirm(`确认将 ${row.employeeName} 从「${row.name}」退课？`, '退课确认', { type: 'warning' })
  const res = await request.post('/api/course/admin-drop', { employeeCourseId: row.id })
  if (res.code === 200) {
    ElMessage.success('退课成功')
    load()
  } else {
    ElMessage.error(res.msg || '操作失败')
  }
}

// ---- 录入成绩 ----
const showGrade = ref(false)
const gradeForm = reactive({ employeeCourseId: null, employeeName: '', courseName: '', score: null })

function openGrade(row) {
  Object.assign(gradeForm, { employeeCourseId: row.id, employeeName: row.employeeName, courseName: row.name, score: row.score || 0 })
  showGrade.value = true
}
async function handleGrade() {
  const res = await request.put('/api/course/record-grade', { employeeCourseId: gradeForm.employeeCourseId, score: gradeForm.score })
  if (res.code === 200) {
    ElMessage.success('成绩录入成功')
    showGrade.value = false
    load()
  } else {
    ElMessage.error(res.msg || '操作失败')
  }
}

onMounted(() => load())
</script>

<style scoped>
.table-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
