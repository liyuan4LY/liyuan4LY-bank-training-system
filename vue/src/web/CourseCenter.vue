<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="card search-bar">
      <el-row :gutter="16" align="middle">
        <el-col :span="4">
          <el-input v-model="query.name" placeholder="课程名称" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.no" placeholder="课程编号" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-input v-model="query.teacher" placeholder="讲师" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.status" placeholder="状态" clearable @change="load">
            <el-option label="进行中" value="ACTIVE" />
            <el-option label="已结束" value="INACTIVE" />
          </el-select>
        </el-col>
        <el-col :span="4">
          <el-select v-model="sortKey" placeholder="排序" clearable @change="load">
            <el-option label="按开课时间降序" value="startDate_desc" />
            <el-option label="按开课时间升序" value="startDate_asc" />
            <el-option label="报名人数降序" value="enrolled_desc" />
            <el-option label="报名人数升序" value="enrolled_asc" />
          </el-select>
        </el-col>
        <el-col :span="4">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 课程卡片列表 -->
    <div class="course-grid" v-loading="loading">
      <div v-if="tableData.length === 0 && !loading" class="empty-tip">
        <img :src="icon('inbox')" class="empty-icon" />
        <p>暂无可选课程</p>
      </div>
      <div v-for="course in tableData" :key="course.id" class="course-card card" :class="{ 'course-inactive': course.status !== 'ACTIVE' }">
        <div class="course-header">
          <div style="display:flex;gap:6px;align-items:center">
            <el-tag :type="course.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ course.status === 'ACTIVE' ? '进行中' : '已结束' }}
            </el-tag>
            <el-tag v-if="completedMap[course.id]" type="success" size="small">已完成</el-tag>
            <el-tag v-else-if="enrolledMap[course.id]" type="warning" size="small">已报名</el-tag>
          </div>
          <span class="course-no">{{ course.no }}</span>
        </div>
        <h3 class="course-name">{{ course.name }}</h3>
        <p class="course-desc">{{ course.description || '暂无描述' }}</p>
        <div class="course-info">
          <div class="info-item">
            <img :src="icon('user')" class="info-icon" />
            <span>{{ course.teacher || '-' }}</span>
          </div>
          <div class="info-item">
            <img :src="icon('map-pin')" class="info-icon" />
            <span>{{ course.location || '-' }}</span>
          </div>
          <div class="info-item">
            <img :src="icon('clock')" class="info-icon" />
            <span>{{ course.times || '-' }} 课时</span>
          </div>
          <div class="info-item">
            <img :src="icon('calendar')" class="info-icon" />
            <span>{{ course.startDate || '-' }} ~ {{ course.endDate || '-' }}</span>
          </div>
        </div>
        <div class="course-footer">
          <div class="capacity-bar">
            <el-progress
              :percentage="course.capacity ? Math.round((course.enrolled || 0) / course.capacity * 100) : 0"
              :stroke-width="8"
              :color="(course.enrolled || 0) >= (course.capacity || 999) ? '#EF4444' : '#5B4CE0'"
            />
            <span class="capacity-text">{{ course.enrolled || 0 }} / {{ course.capacity || '∞' }} 人</span>
          </div>
          <template v-if="completedMap[course.id]">
            <span class="text-completed">已完成</span>
          </template>
          <template v-else-if="enrolledMap[course.id]">
            <el-tooltip :disabled="canDrop(course)" content="课程已开始或已结束，无法退课" placement="top">
              <el-button type="danger" plain :disabled="!canDrop(course)" @click="handleDrop(course.id)" size="default">退课</el-button>
            </el-tooltip>
          </template>
          <template v-else>
            <el-button type="primary" :disabled="!canEnroll(course)" @click="handleEnroll(course.id)" size="default">报名</el-button>
          </template>
        </div>
      </div>
    </div>

    <!-- 分页 -->
    <div class="card pagination-wrap" v-if="total > 0">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :page-sizes="[9, 18, 36]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        background
        @size-change="load"
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

function icon(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}

const query = reactive({ name: '', teacher: '', status: '', no: '' })
const sortKey = ref('')
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(9)
const loading = ref(false)
const enrolledMap = ref({})
const completedMap = ref({})

async function loadEnrolledCourses() {
  try {
    const res = await request.get('/api/course/enrollments', { params: { pageNum: 1, pageSize: 200 } })
    if (res.code === 200) {
      const enrolled = {}
      const completed = {}
      ;(res.data?.list || []).forEach(ec => {
        if (ec.status === 'ENROLLED') enrolled[ec.courseId] = true
        else if (ec.status === 'COMPLETED') completed[ec.courseId] = true
      })
      enrolledMap.value = enrolled
      completedMap.value = completed
    }
  } catch { /* ignore */ }
}

async function load() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value, name: query.name, teacher: query.teacher, no: query.no }
    if (query.status) params.status = query.status
    if (sortKey.value) {
      const [field, dir] = sortKey.value.split('_')
      params.sortBy = field
      params.sortOrder = dir
    }
    const res = await request.get('/api/course/page', { params })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    }
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  Object.assign(query, { name: '', teacher: '', status: '', no: '' })
  sortKey.value = ''
  pageNum.value = 1
  load()
}

function canEnroll(course) {
  if (course.status !== 'ACTIVE') return false
  if ((course.enrolled || 0) >= (course.capacity || 999)) return false
  if (course.startDate) {
    const start = new Date(course.startDate)
    const today = new Date()
    today.setHours(0,0,0,0)
    if (today >= start) return false
  }
  return true
}

function canDrop(course) {
  if (course.status !== 'ACTIVE') return false
  if (course.startDate) {
    const start = new Date(course.startDate)
    const today = new Date()
    today.setHours(0,0,0,0)
    if (today >= start) return false
  }
  return true
}

async function handleEnroll(courseId) {
  await ElMessageBox.confirm('确认报名该课程？', '报名确认', { type: 'info' })
  try {
    const res = await request.post('/api/course/enroll', { courseId })
    if (res.code === 200) {
      ElMessage.success('报名成功')
      load()
      loadEnrolledCourses()
    } else {
      ElMessage.error(res.msg || '报名失败')
    }
  } catch (err) {
    ElMessage.error('报名请求失败')
  }
}

async function handleDrop(courseId) {
  await ElMessageBox.confirm('确认退课？退课后可重新报名', '退课确认', { type: 'warning' })
  try {
    const res = await request.post('/api/course/drop', { courseId })
    if (res.code === 200) {
      ElMessage.success('已退课')
      load()
      loadEnrolledCourses()
    } else {
      ElMessage.error(res.msg || '退课失败')
    }
  } catch (err) {
    ElMessage.error('退课请求失败')
  }
}

onMounted(() => {
  load()
  loadEnrolledCourses()
})
</script>

<style scoped>
.course-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 20px;
  min-height: 200px;
  margin-top: 20px;
}
.empty-tip {
  grid-column: 1 / -1;
  text-align: center;
  padding: 60px 0;
  color: #999;
}
.empty-icon {
  width: 48px;
  height: 48px;
  opacity: 0.4;
  margin-bottom: 12px;
}
.course-card {
  display: flex;
  flex-direction: column;
  padding: 20px;
  transition: transform 0.2s, box-shadow 0.2s;
}
.course-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(91, 76, 224, 0.12);
}
.course-inactive {
  opacity: 0.65;
  border-left: 3px solid #ccc;
}
.course-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.course-no {
  font-size: 12px;
  color: #999;
}
.course-name {
  font-size: 17px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0 0 8px;
}
.course-desc {
  font-size: 13px;
  color: #666;
  line-height: 1.5;
  margin: 0 0 14px;
  flex: 1;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.course-info {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-bottom: 16px;
}
.info-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #555;
}
.info-icon {
  width: 14px;
  height: 14px;
  opacity: 0.55;
}
.course-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.capacity-bar {
  flex: 1;
}
.capacity-text {
  font-size: 12px;
  color: #888;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}
.text-completed {
  color: #67c23a;
  font-weight: 600;
  font-size: 14px;
}
</style>
