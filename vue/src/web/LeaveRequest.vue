<template>
  <div class="page-container">
    <!-- ======= 员工视图: 我的请假 ======= -->
    <template v-if="isEmployee">
      <!-- 提交请假 -->
      <div class="card">
        <div class="section-header">
          <h3 class="section-title">提交请假申请</h3>
        </div>
        <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" style="max-width:600px">
          <el-form-item label="请假类型" prop="leaveType">
            <el-select v-model="form.leaveType" placeholder="请选择">
              <el-option label="病假" value="SICK" />
              <el-option label="事假" value="PERSONAL" />
              <el-option label="年假" value="ANNUAL" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
          <el-form-item label="结束日期" prop="endDate">
            <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
          <el-form-item label="请假原因" prop="reason">
            <el-input v-model="form.reason" type="textarea" :rows="3" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="submitting" @click="handleSubmit">提交申请</el-button>
          </el-form-item>
        </el-form>
      </div>

      <!-- 我的请假记录 -->
      <div class="card" style="margin-top: 20px;">
        <div class="section-header">
          <h3 class="section-title">我的请假记录</h3>
          <el-select v-model="myQuery.status" placeholder="状态筛选" style="width:120px"  clearable @change="loadMyPage">
              <el-option label="待审批" value="PENDING" />
              <el-option label="已批准" value="APPROVED" />
              <el-option label="已拒绝" value="REJECTED" />
            </el-select>
        </div>
        <el-table :data="myList" stripe v-loading="loadingMy" empty-text="暂无记录" resizable @sort-change="handleMySortChange">
          <el-table-column prop="leaveType" label="类型" width="80" sortable="custom">
            <template #default="{ row }">{{ leaveTypeLabel(row.leaveType) }}</template>
          </el-table-column>
          <el-table-column prop="startDate" label="开始" width="110" sortable="custom" />
          <el-table-column prop="endDate" label="结束" width="110" sortable="custom" />
          <el-table-column prop="days" label="天数" width="70" align="center" sortable="custom" />
          <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" width="100" align="center" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="leaveTag(row.status)" size="small">{{ leaveLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="approverName" label="审批人" width="90" />
          <el-table-column prop="approveComment" label="审批意见" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 'PENDING'" link type="primary" @click="handleEdit(row)">编辑</el-button>
              <el-button v-if="row.status === 'PENDING'" link type="warning" @click="handleWithdraw(row.id)">撤回</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pagination-wrap">
          <el-pagination v-model:current-page="myPageNum" v-model:page-size="myPageSize" :page-sizes="[10,20,50]" :total="myTotal" layout="total, sizes, prev, pager, next" background @size-change="loadMyPage" @current-change="loadMyPage" />
        </div>
      </div>

      <!-- 编辑请假申请 -->
      <el-dialog v-model="editVisible" title="修改请假申请" width="500px" destroy-on-close>
        <el-form ref="editFormRef" :model="editForm" :rules="rules" label-width="90px">
          <el-form-item label="请假类型" prop="leaveType">
            <el-select v-model="editForm.leaveType" placeholder="请选择">
              <el-option label="病假" value="SICK" />
              <el-option label="事假" value="PERSONAL" />
              <el-option label="年假" value="ANNUAL" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker v-model="editForm.startDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
          <el-form-item label="结束日期" prop="endDate">
            <el-date-picker v-model="editForm.endDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
          <el-form-item label="请假原因" prop="reason">
            <el-input v-model="editForm.reason" type="textarea" :rows="3" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="editVisible = false">取消</el-button>
          <el-button type="primary" :loading="editing" @click="handleEditSubmit">保存修改</el-button>
        </template>
      </el-dialog>
    </template>

    <!-- ======= 管理员视图: 请假审批 ======= -->
    <template v-else>
      <div class="card search-bar">
        <el-row :gutter="16" align="middle">
          <el-col :span="4">
            <el-input v-model="query.username" placeholder="员工工号" clearable @keyup.enter="loadPage" />
          </el-col>
          <el-col :span="4">
            <el-input v-model="query.employeeName" placeholder="员工姓名" clearable @keyup.enter="loadPage" />
          </el-col>
          <el-col :span="4">
            <el-select v-model="query.status" placeholder="状态筛选" clearable>
              <el-option label="待审批" value="PENDING" />
              <el-option label="已批准" value="APPROVED" />
              <el-option label="已拒绝" value="REJECTED" />
            </el-select>
          </el-col>
          <el-col :span="6">
            <el-button type="primary" @click="loadPage">搜索</el-button>
            <el-button @click="Object.assign(query, { status: '', username: '', employeeName: '' }); loadPage()">重置</el-button>
          </el-col>
        </el-row>
      </div>

      <div class="card" style="margin-top: 20px;">
        <el-table :data="tableData" stripe v-loading="loading" @sort-change="handleSortChange" resizable>
          <el-table-column prop="id" label="ID" width="60" sortable="custom" />
          <el-table-column prop="employeeName" label="员工" width="90" sortable="custom" />
          <el-table-column prop="leaveType" label="类型" width="80" sortable="custom">
            <template #default="{ row }">
              {{ leaveTypeLabel(row.leaveType) }}
            </template>
          </el-table-column>
          <el-table-column prop="startDate" label="开始" width="110" sortable="custom" />
          <el-table-column prop="endDate" label="结束" width="110" sortable="custom" />
          <el-table-column prop="days" label="天数" width="70" align="center" sortable="custom" />
          <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" width="100" align="center" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="leaveTag(row.status)" size="small">{{ leaveLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 'PENDING'">
                <el-button link type="success" @click="handleApprove(row.id)">批准</el-button>
                <el-button link type="danger" @click="handleReject(row.id)">拒绝</el-button>
              </template>
              <span v-else class="text-muted">已处理</span>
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
            @size-change="loadPage"
            @current-change="loadPage"
          />
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const route = useRoute()
const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))
const isEmployee = computed(() => route.name === 'MyLeave' || user.value.role === 'EMPLOYEE')

function leaveLabel(s) {
  return { PENDING: '待审批', APPROVED: '已批准', REJECTED: '已拒绝', WITHDRAWN: '已撤回' }[s] || s
}
function leaveTag(s) {
  return { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', WITHDRAWN: 'info' }[s] || 'info'
}
function leaveTypeLabel(t) {
  return { SICK: '病假', PERSONAL: '事假', ANNUAL: '年假', OTHER: '其他' }[t] || t
}

// ===== 员工部分 =====
const formRef = ref(null)
const submitting = ref(false)
const form = reactive({ leaveType: '', startDate: '', endDate: '', reason: '' })
const rules = {
  leaveType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  reason: [{ required: true, message: '请输入原因', trigger: 'blur' }],
}
const myList = ref([])
const loadingMy = ref(false)
const myQuery = reactive({ status: '' })
const myPageNum = ref(1)
const myPageSize = ref(10)
const myTotal = ref(0)
const mySortBy = ref('')
const mySortOrder = ref('')

async function loadMyPage() {
  loadingMy.value = true
  try {
    const res = await request.get('/api/leave-request/my-page', {
      params: { pageNum: myPageNum.value, pageSize: myPageSize.value, status: myQuery.status || undefined, sortBy: mySortBy.value || undefined, sortOrder: mySortOrder.value || undefined }
    })
    if (res.code === 200) {
      myList.value = res.data?.list || []
      myTotal.value = res.data?.total || 0
    }
  } catch (err) {
    ElMessage.error('加载请假记录失败')
  } finally {
    loadingMy.value = false
  }
}

function handleMySortChange({ prop, order }) {
  mySortBy.value = prop || ''
  mySortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  myPageNum.value = 1
  loadMyPage()
}

async function handleSubmit() {
  await formRef.value?.validate()
  submitting.value = true
  try {
    const res = await request.post('/api/leave-request/submit', { ...form })
    if (res.code === 200) {
      ElMessage.success('提交成功')
      Object.assign(form, { leaveType: '', startDate: '', endDate: '', reason: '' })
      formRef.value?.resetFields()
      loadMyPage()
    } else {
      ElMessage.error(res.msg || '提交失败')
    }
  } catch (err) {
    ElMessage.error('提交请求失败')
  } finally {
    submitting.value = false
  }
}

// ===== 撤回请假 =====
async function handleWithdraw(id) {
  await ElMessageBox.confirm('确认撤回该请假申请？', '提示', { type: 'warning' })
  try {
    const res = await request.delete(`/api/leave-request/withdraw/${id}`)
    if (res.code === 200) { ElMessage.success('已撤回'); loadMyPage() }
    else { ElMessage.error(res.msg || '撤回失败') }
  } catch (err) {
    ElMessage.error('撤回请求失败')
  }
}

// ===== 编辑请假 =====
const editVisible = ref(false)
const editing = ref(false)
const editFormRef = ref(null)
const editForm = reactive({ id: null, leaveType: '', startDate: '', endDate: '', reason: '' })

function handleEdit(row) {
  Object.assign(editForm, { id: row.id, leaveType: row.leaveType, startDate: row.startDate, endDate: row.endDate, reason: row.reason })
  editVisible.value = true
}

async function handleEditSubmit() {
  await editFormRef.value?.validate()
  editing.value = true
  try {
    const res = await request.put('/api/leave-request/update', { ...editForm })
    if (res.code === 200) {
      ElMessage.success('修改成功')
      editVisible.value = false
      loadMyPage()
    } else {
      ElMessage.error(res.msg || '修改失败')
    }
  } catch (err) {
    ElMessage.error('修改请求失败')
  } finally {
    editing.value = false
  }
}

// ===== 管理员部分 =====
const query = reactive({ status: '', username: '', employeeName: '' })
const sortBy = ref('')
const sortOrder = ref('')
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

async function loadPage() {
  loading.value = true
  try {
    const res = await request.get('/api/leave-request/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, status: query.status || undefined, username: query.username || undefined, employeeName: query.employeeName || undefined, sortBy: sortBy.value || undefined, sortOrder: sortOrder.value || undefined }
    })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    }
  } catch (err) {
    ElMessage.error('加载审批列表失败')
  } finally {
    loading.value = false
  }
}

function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  loadPage()
}

async function handleApprove(id) {
  const { value } = await ElMessageBox.prompt('审批意见（可选）', '批准请假', {
    inputPlaceholder: '请输入审批意见',
    confirmButtonText: '批准',
    cancelButtonText: '取消',
    inputType: 'textarea',
  })
  try {
    const res = await request.put(`/api/leave-request/approve/${id}`, { approveComment: value || '' })
    if (res.code === 200) { ElMessage.success('已批准'); loadPage() }
    else { ElMessage.error(res.msg || '批准失败') }
  } catch (err) {
    ElMessage.error('批准请求失败')
  }
}

async function handleReject(id) {
  const { value } = await ElMessageBox.prompt('拒绝原因（必填）', '拒绝请假', {
    inputPlaceholder: '请输入拒绝原因',
    confirmButtonText: '拒绝',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputValidator: v => (v && v.trim()) ? true : '请输入拒绝原因',
  })
  try {
    const res = await request.put(`/api/leave-request/reject/${id}`, { approveComment: value })
    if (res.code === 200) { ElMessage.success('已拒绝'); loadPage() }
    else { ElMessage.error(res.msg || '拒绝失败') }
  } catch (err) {
    ElMessage.error('拒绝请求失败')
  }
}

onMounted(() => {
  if (isEmployee.value) {
    loadMyPage()
  } else {
    loadPage()
  }
})
</script>

<style scoped>
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.section-title {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.text-muted {
  color: #ccc;
  font-size: 13px;
}
</style>
