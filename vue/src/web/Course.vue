<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="card search-bar">
      <el-row :gutter="16" align="middle">
        <el-col :span="5">
          <el-input v-model="query.name" placeholder="课程名称" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.no" placeholder="课程编号" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.teacher" placeholder="讲师" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.status" placeholder="状态" clearable>
            <el-option label="进行中" value="ACTIVE" />
            <el-option label="已结束" value="INACTIVE" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 操作栏 + 表格 -->
    <div class="card" style="margin-top: 20px;">
      <div class="table-toolbar">
        <el-button type="primary" @click="openDialog(null)">
          <img :src="icon('plus')" class="btn-icon" /> 添加课程
        </el-button>
        <el-button type="danger" :disabled="selectedIds.length === 0" @click="handleBatchDelete">
          批量删除 ({{ selectedIds.length }})
        </el-button>
      </div>

      <el-table :data="tableData" stripe @selection-change="onSelect" @sort-change="handleSortChange" v-loading="loading" resizable>
        <el-table-column type="selection" width="48" />
        <el-table-column prop="id" label="ID" width="60" sortable="custom" />
        <el-table-column prop="name" label="课程名称" min-width="140" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="no" label="编号" width="100" sortable="custom" />
        <el-table-column prop="teacher" label="讲师" width="100" sortable="custom" />
        <el-table-column prop="times" label="课时" width="70" align="center" sortable="custom" />
        <el-table-column prop="location" label="地点" width="120" show-overflow-tooltip sortable="custom" />
        <el-table-column label="培训日期" min-width="180">
          <template #default="{ row }">
            {{ row.startDate || '-' }} ~ {{ row.endDate || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="人数" width="100" align="center">
          <template #default="{ row }">{{ row.enrolled || 0 }} / {{ row.capacity || '-' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.status === 'ACTIVE' ? '进行中' : '已结束' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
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

    <!-- 添加 / 编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑课程' : '添加课程'" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="课程名称" prop="name">
              <el-input v-model="form.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="编号" prop="no">
              <el-input v-model="form.no" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="讲师" prop="teacher">
              <el-input v-model="form.teacher" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="课时">
              <el-input v-model="form.times" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="培训地点">
              <el-input v-model="form.location" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="容量">
              <el-input-number v-model="form.capacity" :min="1" style="width:100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="开始日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">进行中</el-radio>
            <el-radio value="INACTIVE">已结束</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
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

// ---- 查询 ----
const query = reactive({ name: '', no: '', teacher: '', status: '' })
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
    const res = await request.get('/api/course/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, name: query.name, no: query.no, teacher: query.teacher, status: query.status, sortBy: sortBy.value || undefined, sortOrder: sortOrder.value || undefined }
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
  Object.assign(query, { name: '', no: '', teacher: '', status: '' })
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
const form = reactive({ id: null, name: '', no: '', teacher: '', times: '', location: '', capacity: null, startDate: '', endDate: '', status: 'ACTIVE', description: '' })
const rules = {
  name: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
  no: [{ required: true, message: '请输入课程编号', trigger: 'blur' }],
}

function openDialog(row) {
  if (row) {
    Object.assign(form, { ...row })
  } else {
    Object.assign(form, { id: null, name: '', no: '', teacher: '', times: '', location: '', capacity: null, startDate: '', endDate: '', status: 'ACTIVE', description: '' })
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  await formRef.value?.validate()
  submitting.value = true
  try {
    const url = form.id ? '/api/course/update' : '/api/course/add'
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
  await ElMessageBox.confirm('确认删除该课程？', '提示', { type: 'warning' })
  try {
    const res = await request.delete('/api/course/batch', { data: { ids: [id] } })
    if (res.code === 200) { ElMessage.success('删除成功'); load() }
    else { ElMessage.error(res.msg || '删除失败') }
  } catch { ElMessage.error('删除请求失败') }
}
async function handleBatchDelete() {
  await ElMessageBox.confirm(`确认删除选中的 ${selectedIds.value.length} 门课程？`, '批量删除', { type: 'warning' })
  try {
    const res = await request.delete('/api/course/batch', { data: { ids: selectedIds.value } })
    if (res.code === 200) { ElMessage.success('删除成功'); load() }
    else { ElMessage.error(res.msg || '批量删除失败') }
  } catch { ElMessage.error('批量删除请求失败') }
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