<template>
  <div class="page-container">
    <div class="card">
      <div class="section-header">
        <h3 class="section-title">我的课程</h3>
        <el-radio-group v-model="statusFilter" size="small" @change="resetAndLoad">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="ENROLLED">学习中</el-radio-button>
          <el-radio-button value="COMPLETED">已完成</el-radio-button>
          <el-radio-button value="DROPPED">已退课</el-radio-button>
        </el-radio-group>
      </div>

      <!-- 搜索栏 -->
      <div class="search-bar">
        <el-input v-model="search.name" placeholder="课程名称" clearable size="small" style="width:140px" @keyup.enter="resetAndLoad" />
        <el-input v-model="search.no" placeholder="课程编号" clearable size="small" style="width:120px" @keyup.enter="resetAndLoad" />
        <el-input v-model="search.teacher" placeholder="老师" clearable size="small" style="width:110px" @keyup.enter="resetAndLoad" />
        <el-input v-model="search.location" placeholder="地点" clearable size="small" style="width:110px" @keyup.enter="resetAndLoad" />
        <el-input v-model.number="search.times" placeholder="课时" clearable size="small" style="width:90px" type="number" @keyup.enter="resetAndLoad" />
        <el-button type="primary" size="small" @click="resetAndLoad">搜索</el-button>
        <el-button size="small" @click="handleReset">重置</el-button>
      </div>

      <el-table :data="tableData" stripe v-loading="loading" empty-text="暂无课程" border resizable @sort-change="handleSortChange">
        <el-table-column prop="no" label="编号" width="110" sortable="custom" />
        <el-table-column prop="name" label="课程名称" min-width="150" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="times" label="课时" width="70" align="center" sortable="custom" />
        <el-table-column prop="teacher" label="老师" width="100" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="location" label="地点" width="120" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="startDate" label="开始时间" width="120" sortable="custom" />
        <el-table-column prop="endDate" label="结束时间" width="120" sortable="custom" />
        <el-table-column label="选课时间" width="170" sortable="custom" prop="enrollTime">
          <template #default="{ row }">{{ formatTime(row.enrollTime) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="成绩" width="70" align="center" sortable="custom">
          <template #default="{ row }">{{ row.score != null ? row.score : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'ENROLLED'">
              <el-tooltip v-if="!canDrop(row)" :content="dropDisabledReason(row)" placement="top">
                <el-button link type="danger" disabled>退课</el-button>
              </el-tooltip>
              <el-button v-else link type="danger" @click="handleDrop(row.courseId)">退课</el-button>
            </template>
            <span v-else class="text-muted">-</span>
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const statusFilter = ref('')
const search = reactive({ name: '', no: '', teacher: '', location: '', times: null })
const sortBy = ref('')
const sortOrder = ref('')
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

function statusLabel(s) {
  return { ENROLLED: '学习中', COMPLETED: '已完成', DROPPED: '已退课' }[s] || s
}
function statusTag(s) {
  return { ENROLLED: '', COMPLETED: 'success', DROPPED: 'danger' }[s] || 'info'
}
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

function canDrop(row) {
  if (row.courseStatus && row.courseStatus !== 'ACTIVE') return false
  if (row.startDate) {
    const today = new Date().toISOString().slice(0, 10)
    if (today >= row.startDate) return false
  }
  return true
}

function dropDisabledReason(row) {
  if (row.courseStatus && row.courseStatus !== 'ACTIVE') return '课程已停用，无法退课'
  if (row.startDate) {
    const today = new Date().toISOString().slice(0, 10)
    if (today >= row.startDate) return '课程已开始，无法退课'
  }
  return ''
}

function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  load()
}

function resetAndLoad() {
  pageNum.value = 1
  load()
}

function handleReset() {
  Object.assign(search, { name: '', no: '', teacher: '', location: '', times: null })
  statusFilter.value = ''
  sortBy.value = ''
  sortOrder.value = ''
  resetAndLoad()
}

async function load() {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      status: statusFilter.value || undefined,
      name: search.name || undefined,
      no: search.no || undefined,
      teacher: search.teacher || undefined,
      location: search.location || undefined,
      times: search.times || undefined,
      sortBy: sortBy.value || undefined,
      sortOrder: sortOrder.value || undefined,
    }
    const res = await request.get('/api/course/enrollments', { params })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    } else {
      ElMessage.error(res.msg || '加载失败')
    }
  } catch (e) {
    ElMessage.error('网络请求失败')
  } finally {
    loading.value = false
  }
}

async function handleDrop(courseId) {
  await ElMessageBox.confirm('确认退选该课程？退课后需重新报名。', '退课确认', { type: 'warning' })
  try {
    const res = await request.post('/api/course/drop', { courseId })
    if (res.code === 200) {
      ElMessage.success('退课成功')
      load()
    } else {
      ElMessage.error(res.msg || '退课失败')
    }
  } catch (e) {
    ElMessage.error('网络请求失败')
  }
}

onMounted(() => load())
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
.search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.text-muted {
  color: #ccc;
}
</style>
