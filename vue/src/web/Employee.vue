<template>
  <div class="page-container">
    <!-- 搜索栏 -->
    <div class="search-bar card">
      <el-row :gutter="16" align="middle">
        <el-col :span="5">
          <el-input v-model="query.name" placeholder="姓名" clearable prefix-icon="Search" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.username" placeholder="工号" clearable />
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.department" placeholder="部门" clearable>
            <el-option v-for="d in departments" :key="d" :label="d" :value="d" />
          </el-select>
        </el-col>
        <el-col :span="3">
          <el-select v-model="query.status" placeholder="状态" clearable>
            <el-option label="在职" value="ACTIVE" />
            <el-option label="离职" value="INACTIVE" />
          </el-select>
        </el-col>
        <el-col :span="8" class="search-actions">
          <el-button type="primary" @click="loadData">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
          <el-button type="success" @click="openAdd">新增员工</el-button>
          <el-button type="danger" plain :disabled="!selectedIds.length" @click="handleBatchDelete">批量删除</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 表格 -->
    <div class="card">
      <el-table :data="tableData" v-loading="loading" @selection-change="onSelectChange" @sort-change="handleSortChange" stripe resizable>
        <el-table-column type="selection" width="45" />
        <el-table-column prop="username" label="工号" width="100" sortable="custom" />
        <el-table-column prop="name" label="姓名" width="100" sortable="custom" />
        <el-table-column prop="sex" label="性别" width="70">
          <template #default="{ row }">{{ row.sex === '男' ? '男' : '女' }}</template>
        </el-table-column>
        <el-table-column prop="department" label="部门" width="120" sortable="custom" />
        <el-table-column prop="position" label="职位" width="110" sortable="custom" />
        <el-table-column prop="phone" label="手机号" width="130" sortable="custom" />
        <el-table-column prop="email" label="邮箱" min-width="160" show-overflow-tooltip />
        <el-table-column prop="birth" label="出生日期" width="110" sortable="custom" />
        <el-table-column prop="hireDate" label="入职日期" width="110" sortable="custom" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.status === 'ACTIVE' ? '在职' : '离职' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" size="small" @click="handleResetPwd(row)">重置密码</el-button>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @change="loadData"
        />
      </div>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑员工' : '新增员工'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="80px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="工号" prop="username">
              <el-input v-model="form.username" :disabled="isEdit" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别">
              <el-radio-group v-model="form.sex">
                <el-radio value="男">男</el-radio>
                <el-radio value="女">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门" prop="department">
              <el-select v-model="form.department" filterable allow-create placeholder="选择部门">
                <el-option v-for="d in departments" :key="d" :label="d" :value="d" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职位">
              <el-input v-model="form.position" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出生日期">
              <el-date-picker v-model="form.birth" type="date" value-format="YYYY-MM-DD" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="入职日期">
              <el-date-picker v-model="form.hireDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status">
                <el-option label="在职" value="ACTIVE" />
                <el-option label="离职" value="INACTIVE" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const selectedIds = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref(null)

const departments = ref(['零售银行部', '公司银行部', '风险管理部', '信息技术部', '人力资源部', '运营管理部', '合规管理部'])

const query = reactive({ name: '', username: '', department: '', status: '' })
const sortBy = ref('')
const sortOrder = ref('')
const form = ref({ username: '', name: '', sex: '男', department: '', position: '', phone: '', email: '', birth: '', hireDate: '', status: 'ACTIVE', password: 'employee123456' })

const formRules = {
  username: [{ required: true, message: '请输入工号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ pattern: /^[\w.-]+@[\w.-]+\.\w+$/, message: '邮箱格式不正确', trigger: 'blur' }],
}

function resetQuery() {
  Object.assign(query, { name: '', username: '', department: '', status: '' })
  pageNum.value = 1
  loadData()
}

function onSelectChange(rows) {
  selectedIds.value = rows.map(r => r.id)
}

async function loadData() {
  loading.value = true
  try {
    const res = await request.get('/api/employee/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, ...query, sortBy: sortBy.value || undefined, sortOrder: sortOrder.value || undefined }
    })
    if (res.code === 200) {
      tableData.value = res.data.list || []
      total.value = res.data.total || 0
    }
  } finally {
    loading.value = false
  }
}

function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  loadData()
}

function openAdd() {
  isEdit.value = false
  form.value = { username: '', name: '', sex: '男', department: '', position: '', phone: '', email: '', birth: '', hireDate: '', status: 'ACTIVE', password: 'employee123456' }
  dialogVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  form.value = { ...row }
  dialogVisible.value = true
}

async function handleSubmit() {
  await formRef.value.validate()
  submitting.value = true
  try {
    const api = isEdit.value ? '/api/employee/update' : '/api/employee/add'
    const method = isEdit.value ? 'put' : 'post'
    const res = await request[method](api, form.value)
    if (res.code === 200) {
      ElMessage.success(isEdit.value ? '更新成功' : '新增成功')
      dialogVisible.value = false
      loadData()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } finally {
    submitting.value = false
  }
}

function handleDelete(row) {
  const msg = row.status === 'ACTIVE'
    ? `员工 "${row.name}" 当前状态为在职，确定删除？`
    : `确定删除员工 "${row.name}" 吗？`
  ElMessageBox.confirm(msg, '删除确认', { type: 'warning' }).then(async () => {
    const res = await request.delete('/api/employee/batch', { data: { ids: [row.id] } })
    if (res.code === 200) { ElMessage.success('删除成功'); loadData() }
    else ElMessage.error(res.msg || '删除失败')
  }).catch(() => {})
}

function handleBatchDelete() {
  ElMessageBox.confirm(`确定删除选中的 ${selectedIds.value.length} 名员工吗？`, '批量删除', { type: 'warning' }).then(async () => {
    const res = await request.delete('/api/employee/batch', { data: { ids: selectedIds.value } })
    if (res.code === 200) { ElMessage.success('删除成功'); loadData() }
    else ElMessage.error(res.msg || '删除失败')
  }).catch(() => {})
}

function handleResetPwd(row) {
  ElMessageBox.confirm(`重置 "${row.name}" 的密码为默认密码？`, '重置密码', { type: 'warning' }).then(async () => {
    const res = await request.put(`/api/employee/reset-password/${row.id}`)
    if (res.code === 200) ElMessage.success('密码已重置')
    else ElMessage.error(res.msg || '重置失败')
  }).catch(() => {})
}

onMounted(loadData)
</script>

<style scoped>
.page-container { max-width: 1400px; }
.card { background: #fff; border-radius: 14px; padding: 20px; margin-bottom: 16px; box-shadow: 0 1px 3px rgba(0,0,0,0.04); }
.search-bar { margin-bottom: 16px; }
.search-actions { display: flex; gap: 8px; justify-content: flex-end; }
.pagination-wrap { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
