<template>
  <div class="home">
    <!-- 欢迎卡片 -->
    <div class="welcome-card">
      <div class="welcome-text">
        <h1>{{ greeting }}，{{ user.name || '用户' }} 👋</h1>
        <p>{{ roleLabel }} · {{ user.username || '' }}</p>
      </div>
      <img src="@/images/transparent-hrcb.png" alt="" class="welcome-img" />
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div class="stat-card" v-for="stat in stats" :key="stat.label">
        <div class="stat-icon-wrap" :style="{ background: stat.bg }">
          <img :src="getIcon(stat.icon)" class="stat-icon" />
        </div>
        <div class="stat-info">
          <div class="stat-value">{{ stat.value }}</div>
          <div class="stat-label">{{ stat.label }}</div>
        </div>
      </div>
    </div>

    <!-- 快捷操作 -->
    <div class="section-header">
      <h3>快捷操作</h3>
    </div>
    <div class="quick-grid">
      <div class="quick-card" v-for="action in quickActions" :key="action.path" @click="$router.push(action.path)">
        <div class="quick-icon-wrap" :style="{ background: action.bg }">
          <img :src="getIcon(action.icon)" class="quick-icon" />
        </div>
        <span class="quick-label">{{ action.label }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import request from '@/utils/request'

const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 12) return '上午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const roleLabel = computed(() => {
  const map = { EMPLOYEE: '员工', ADMIN: '管理员', SUPER_ADMIN: '超级管理员' }
  return map[user.value.role] || '用户'
})

function getIcon(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}

const stats = ref([])

function initStats() {
  const role = user.value.role
  if (role === 'EMPLOYEE') {
    return [
      { label: '进行中课程', value: 0, icon: 'book-open', bg: '#eef2ff' },
      { label: '未读通知', value: 0, icon: 'bell', bg: '#fef3c7' },
      { label: '待审请假', value: 0, icon: 'clipboard', bg: '#dcfce7' },
      { label: '培训资料', value: 0, icon: 'folder', bg: '#fce7f3' },
    ]
  }
  // ADMIN / SUPER_ADMIN
  return [
    { label: '员工总数', value: 0, icon: 'users', bg: '#eef2ff' },
    { label: '未读通知', value: 0, icon: 'bell', bg: '#fef3c7' },
    { label: '待审请假', value: 0, icon: 'clipboard', bg: '#dcfce7' },
    { label: '培训资料', value: 0, icon: 'folder', bg: '#fce7f3' },
  ]
}

const quickActions = computed(() => {
  const role = user.value.role
  if (role === 'EMPLOYEE') {
    return [
      { label: '浏览课程', icon: 'compass', path: '/course-center', bg: '#eef2ff' },
      { label: '我的课程', icon: 'book-open', path: '/my-courses', bg: '#dcfce7' },
      { label: '申请请假', icon: 'calendar', path: '/my-leave', bg: '#fef3c7' },
      { label: '我的考勤', icon: 'alert-circle', path: '/my-absence', bg: '#fee2e2' },
      { label: '通知中心', icon: 'bell', path: '/notification', bg: '#e0e7ff' },
      { label: '培训资料', icon: 'folder', path: '/training-file', bg: '#fce7f3' },
      { label: '个人信息', icon: 'user', path: '/profile', bg: '#f1f5f9' },
    ]
  }
  const adminActions = [
    { label: '员工管理', icon: 'users', path: '/employee', bg: '#eef2ff' },
    { label: '课程管理', icon: 'book', path: '/course', bg: '#dcfce7' },
    { label: '请假审批', icon: 'clipboard', path: '/leave-approve', bg: '#fef3c7' },
    { label: '缺勤管理', icon: 'alert-circle', path: '/absence', bg: '#fce7f3' },
    { label: '培训资料', icon: 'folder', path: '/training-file', bg: '#e0e7ff' },
    { label: '通知中心', icon: 'bell', path: '/notification', bg: '#f1f5f9' },
  ]
  if (role === 'SUPER_ADMIN') {
    adminActions.push(
      { label: '管理员管理', icon: 'shield', path: '/admin-manage', bg: '#fef9c3' },
      { label: '数据库备份', icon: 'database', path: '/db-backup', bg: '#e2e8f0' },
    )
  }
  return adminActions
})

onMounted(async () => {
  stats.value = initStats()
  try {
    const role = user.value.role
    if (role === 'EMPLOYEE') {
      // 员工：获取进行中课程数
      const res = await request.get('/api/course/enrollments', { params: { pageNum: 1, pageSize: 1, status: 'ENROLLED' } })
      if (res.code === 200 && res.data) stats.value[0].value = res.data.total || 0
      // 待审请假数
      const lRes = await request.get('/api/leave-request/my-page', { params: { pageNum: 1, pageSize: 1, status: 'PENDING' } })
      if (lRes.code === 200 && lRes.data) stats.value[2].value = lRes.data.total || 0
    } else {
      // 管理员：获取员工数量
      const eRes = await request.get('/api/employee/count')
      if (eRes.code === 200) stats.value[0].value = eRes.data?.count || 0
      // 待审请假数
      const lRes = await request.get('/api/leave-request/pending-count')
      if (lRes.code === 200) stats.value[2].value = lRes.data || 0
    }
    // 通知数（所有角色）
    const nRes = await request.get('/api/notification/unread-count')
    if (nRes.code === 200) stats.value[1].value = nRes.data || 0
    // 培训资料数
    const fRes = await request.get('/api/file/page', { params: { pageNum: 1, pageSize: 1 } })
    if (fRes.code === 200 && fRes.data) stats.value[3].value = fRes.data.total || 0
  } catch (e) { /* ignore */ }
})
</script>

<style scoped>
.home {
  max-width: 100%;
}

/* 欢迎卡片 */
.welcome-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: linear-gradient(135deg, #0ea5e9 0%, #818cf8 50%, #10b981 100%);
  border-radius: 16px;
  padding: 32px 40px;
  margin-bottom: 24px;
  color: #fff;
  overflow: hidden;
  position: relative;
}
.welcome-text h1 {
  font-size: 24px;
  font-weight: 700;
  margin-bottom: 6px;
}
.welcome-text p {
  font-size: 14px;
  opacity: 0.85;
}
.welcome-img {
  height: 80px;
  opacity: 0.25;
  position: absolute;
  right: 40px;
}

/* 统计卡片 */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 28px;
}
.stat-card {
  background: #fff;
  border-radius: 14px;
  padding: 20px;
  display: flex;
  align-items: center;
  gap: 14px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  transition: transform 0.2s, box-shadow 0.2s;
}
.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0,0,0,0.08);
}
.stat-icon-wrap {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.stat-icon {
  width: 22px;
  height: 22px;
}
.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #1e293b;
}
.stat-label {
  font-size: 13px;
  color: #94a3b8;
}

/* 快捷操作 */
.section-header {
  margin-bottom: 14px;
}
.section-header h3 {
  font-size: 16px;
  font-weight: 600;
  color: #334155;
}
.quick-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 14px;
}
.quick-card {
  background: #fff;
  border-radius: 14px;
  padding: 20px 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  transition: all 0.2s ease;
}
.quick-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0,0,0,0.08);
}
.quick-icon-wrap {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.quick-icon {
  width: 20px;
  height: 20px;
}
.quick-label {
  font-size: 13px;
  font-weight: 500;
  color: #475569;
}

@media (max-width: 768px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
