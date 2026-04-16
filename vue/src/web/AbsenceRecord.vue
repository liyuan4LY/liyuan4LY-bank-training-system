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
        <el-col :span="5">
          <el-select v-model="query.absenceType" placeholder="缺勤类型" clearable>
            <el-option label="迟到" value="LATE" />
            <el-option label="早退" value="EARLY" />
            <el-option label="旷工" value="ABSENT" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 表格 -->
    <div class="card" style="margin-top: 20px;">
      <div class="table-toolbar">
        <el-button type="primary" @click="openDialog(null)">
          <img :src="icon('plus')" class="btn-icon" /> 添加记录
        </el-button>
        <el-button type="danger" :disabled="selectedIds.length === 0" @click="handleBatchDelete">
          批量删除 ({{ selectedIds.length }})
        </el-button>
      </div>

      <el-table :data="tableData" stripe @selection-change="onSelect" @sort-change="handleSortChange" v-loading="loading" resizable>
        <el-table-column type="selection" width="48" />
        <el-table-column prop="id" label="ID" width="60" sortable="custom" />
        <el-table-column prop="employeeName" label="员工" width="100" sortable="custom" />
        <el-table-column prop="absenceDate" label="缺勤日期" width="120" sortable="custom" />
        <el-table-column prop="absenceType" label="类型" width="80" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.absenceType)" size="small">{{ typeLabel(row.absenceType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="记录时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <!-- 添加/编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑缺勤记录' : '添加缺勤记录'" width="500px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="员工工号" prop="username">
          <el-input v-model="form.username" placeholder="输入员工工号" />
        </el-form-item>
        <el-form-item label="缺勤日期" prop="absenceDate">
          <el-date-picker v-model="form.absenceDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
        </el-form-item>
        <el-form-item label="缺勤类型" prop="absenceType">
          <el-select v-model="form.absenceType" style="width:100%">
            <el-option label="迟到" value="LATE" />
            <el-option label="早退" value="EARLY" />
            <el-option label="旷工" value="ABSENT" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="form.reason" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

function icon(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}
function typeTag(t) {
  return { LATE: 'warning', EARLY: 'warning', ABSENT: 'danger', OTHER: 'info' }[t] || 'info'
}
function typeLabel(t) {
  return { LATE: '迟到', EARLY: '早退', ABSENT: '旷工', OTHER: '其他' }[t] || t
}
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

// ---- 查询 ----
const query = reactive({ username: '', employeeName: '', absenceType: '' })
const sortBy = ref('')
const sortOrder = ref('')
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const res = await request.get('/api/absence-record/page', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        absenceType: query.absenceType || undefined,
        username: query.username || undefined,
        employeeName: query.employeeName || undefined,
        sortBy: sortBy.value || undefined,
        sortOrder: sortOrder.value || undefined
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
  Object.assign(query, { username: '', employeeName: '', absenceType: '' })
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

// ---- 选择 ----
const selectedIds = ref([])
function onSelect(rows) {
  selectedIds.value = rows.map(r => r.id)
}

// ---- 对话框 ----
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, username: '', absenceDate: '', absenceType: '', reason: '', remark: '' })
const rules = {
  username: [{ required: true, message: '请输入员工工号', trigger: 'blur' }],
  absenceDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  absenceType: [{ required: true, message: '请选择类型', trigger: 'change' }],
}

function openDialog(row) {
  if (row) {
    Object.assign(form, { ...row })
  } else {
    Object.assign(form, { id: null, username: '', absenceDate: '', absenceType: '', reason: '', remark: '' })
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  await formRef.value?.validate()
  submitting.value = true
  try {
    const url = form.id ? '/api/absence-record/update' : '/api/absence-record/add'
    const method = form.id ? 'put' : 'post'
    const res = await request[method](url, { ...form })
    if (res.code === 200) {
      ElMessage.success(form.id ? '更新成功' : '添加成功')
      dialogVisible.value = false
      load()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } finally {
    submitting.value = false
  }
}

// ---- 删除 ----
async function handleDelete(id) {
  await ElMessageBox.confirm('确认删除该记录？', '提示', { type: 'warning' })
  const res = await request.delete('/api/absence-record/batch', { data: { ids: [id] } })
  if (res.code === 200) { ElMessage.success('删除成功'); load() }
  else ElMessage.error(res.msg || '删除失败')
}
async function handleBatchDelete() {
  await ElMessageBox.confirm(`确认删除选中的 ${selectedIds.value.length} 条记录？`, '批量删除', { type: 'warning' })
  const res = await request.delete('/api/absence-record/batch', { data: { ids: selectedIds.value } })
  if (res.code === 200) { ElMessage.success('删除成功'); load() }
  else ElMessage.error(res.msg || '删除失败')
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
.btn-icon {
  width: 14px;
  height: 14px;
  margin-right: 4px;
  vertical-align: middle;
  filter: brightness(0) invert(1);
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
