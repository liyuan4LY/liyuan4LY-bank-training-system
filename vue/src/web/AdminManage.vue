<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="card search-bar">
      <el-row :gutter="16" align="middle">
        <el-col :span="4">
          <el-input v-model="query.username" placeholder="用户名" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.name" placeholder="姓名" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.status" placeholder="状态" clearable>
            <el-option label="启用" value="ACTIVE" />
            <el-option label="禁用" value="INACTIVE" />
          </el-select>
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.isSuper" placeholder="角色" clearable>
            <el-option label="超级管理员" :value="1" />
            <el-option label="普通管理员" :value="0" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 表格 -->
    <div class="card">
      <div class="table-toolbar">
        <el-button type="primary" @click="openDialog(null)">
          <img :src="icon('plus')" class="btn-icon" /> 添加管理员
        </el-button>
        <el-button type="danger" :disabled="selectedIds.length === 0" @click="handleBatchDelete">
          批量删除 ({{ selectedIds.length }})
        </el-button>
      </div>

      <el-table :data="tableData" stripe @selection-change="onSelect" @sort-change="handleSortChange" v-loading="loading" resizable>
        <el-table-column type="selection" width="48" />
        <el-table-column prop="id" label="ID" width="60" sortable="custom" />
        <el-table-column prop="username" label="用户名" width="120" sortable="custom" />
        <el-table-column prop="name" label="姓名" width="100" sortable="custom" />
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column label="超级管理员" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.isSuper === 1 ? 'danger' : 'info'" size="small">
              {{ row.isSuper === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.status === 'ACTIVE' ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="warning" @click="handleResetPwd(row.id)">重置密码</el-button>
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
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑管理员' : '添加管理员'" width="500px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="密码" prop="password" v-if="!form.id">
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="超级管理员">
          <el-switch v-model="form.isSuper" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="INACTIVE">禁用</el-radio>
          </el-radio-group>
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
const query = reactive({ username: '', name: '', status: '', isSuper: '' })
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
    const res = await request.get('/api/admin/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, username: query.username || undefined, name: query.name, status: query.status, isSuper: query.isSuper !== '' ? query.isSuper : undefined, sortBy: sortBy.value || undefined, sortOrder: sortOrder.value || undefined }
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
  Object.assign(query, { username: '', name: '', status: '', isSuper: '' })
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
const form = reactive({ id: null, username: '', name: '', password: '', phone: '', email: '', isSuper: 0, status: 'ACTIVE' })
const validatePassword = (rule, value, callback) => {
  if (!form.id && (!value || !value.trim())) return callback(new Error('请输入密码'))
  if (value && (value.length < 8 || value.length > 16)) return callback(new Error('密码长度必须为8-16位'))
  if (value) {
    let types = 0
    if (/[0-9]/.test(value)) types++
    if (/[A-Z]/.test(value)) types++
    if (/[a-z]/.test(value)) types++
    if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>/?~`]/.test(value)) types++
    if (types < 2) return callback(new Error('密码至少包含数字、大写字母、小写字母、特殊字符中的两种'))
  }
  callback()
}

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [{ validator: validatePassword, trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ pattern: /^[\w.-]+@[\w.-]+\.\w+$/, message: '邮箱格式不正确', trigger: 'blur' }],
}

function openDialog(row) {
  if (row) {
    Object.assign(form, { ...row, password: '' })
  } else {
    Object.assign(form, { id: null, username: '', name: '', password: '', phone: '', email: '', isSuper: 0, status: 'ACTIVE' })
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  await formRef.value?.validate()
  submitting.value = true
  try {
    if (form.id) {
      // 编辑: 需要检查目标是否为超管
      const target = tableData.value.find(r => r.id === form.id)
      const verifyPassword = await getVerifyPassword(target)
      const payload = { ...form, verifyPassword }
      delete payload.password
      const res = await request.put('/api/admin/update', payload)
      if (res.code === 200) { ElMessage.success('更新成功'); dialogVisible.value = false; load() }
      else ElMessage.error(res.msg || '更新失败')
    } else {
      const res = await request.post('/api/admin/add', { ...form })
      if (res.code === 200) { ElMessage.success('添加成功'); dialogVisible.value = false; load() }
      else ElMessage.error(res.msg || '添加失败')
    }
  } finally {
    submitting.value = false
  }
}

// ---- 二次验证辅助 ----
async function getVerifyPassword(targetRow) {
  if (targetRow && targetRow.isSuper === 1) {
    const { value } = await ElMessageBox.prompt('该管理员为超级管理员，请输入您的密码进行二次验证', '安全验证', {
      inputType: 'password',
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      inputValidator: v => (v && v.trim()) ? true : '请输入密码',
    })
    return value
  }
  return null
}

// ---- 删除 ----
async function handleDelete(id) {
  const target = tableData.value.find(r => r.id === id)
  const msg = target?.isSuper === 1 ? '该管理员为超级管理员，确认删除？' : '确认删除该管理员？'
  await ElMessageBox.confirm(msg, '提示', { type: 'warning' })
  const verifyPassword = await getVerifyPassword(target)
  const res = await request.delete('/api/admin/batch', { data: { ids: [id], verifyPassword } })
  if (res.code === 200) { ElMessage.success('删除成功'); load() }
  else ElMessage.error(res.msg || '删除失败')
}
async function handleBatchDelete() {
  await ElMessageBox.confirm(`确认删除选中的 ${selectedIds.value.length} 个管理员？`, '批量删除', { type: 'warning' })
  // 如有超管则需验证
  const hasSuper = tableData.value.some(r => selectedIds.value.includes(r.id) && r.isSuper === 1)
  let verifyPassword = null
  if (hasSuper) {
    const { value } = await ElMessageBox.prompt('选中包含超级管理员，请输入您的密码进行二次验证', '安全验证', {
      inputType: 'password', confirmButtonText: '确认', cancelButtonText: '取消',
      inputValidator: v => (v && v.trim()) ? true : '请输入密码',
    })
    verifyPassword = value
  }
  const res = await request.delete('/api/admin/batch', { data: { ids: selectedIds.value, verifyPassword } })
  if (res.code === 200) { ElMessage.success('删除成功'); load() }
  else ElMessage.error(res.msg || '删除失败')
}

// ---- 重置密码 ----
async function handleResetPwd(id) {
  const target = tableData.value.find(r => r.id === id)
  await ElMessageBox.confirm('确认重置该管理员密码为默认密码？', '重置密码', { type: 'warning' })
  const verifyPassword = await getVerifyPassword(target)
  const res = await request.put(`/api/admin/reset-password/${id}`, { verifyPassword })
  if (res.code === 200) ElMessage.success('密码已重置')
  else ElMessage.error(res.msg || '重置失败')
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
