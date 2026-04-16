<template>
  <div class="layout">
    <!-- 侧边栏 -->
    <aside class="sidebar" :class="{ collapsed: isCollapsed }">
      <!-- Logo -->
      <div class="sidebar-logo" @click="$router.push('/home')">
        <img src="@/images/transparent-icon.png" alt="logo" class="logo-img" />
        <Transition name="fade">
          <span v-show="!isCollapsed" class="logo-text">银行员工培训管理系统</span>
        </Transition>
      </div>

      <!-- 导航菜单 -->
      <nav class="sidebar-nav">
        <div class="nav-group" v-for="group in visibleMenuGroups" :key="group.label">
          <div class="nav-group-label" v-show="!isCollapsed">{{ group.label }}</div>
          <router-link
            v-for="item in group.items"
            :key="item.path"
            :to="item.path"
            class="nav-item"
            :class="{ active: currentPath === item.path }"
          >
            <img :src="getIcon(item.icon)" class="nav-icon" />
            <Transition name="fade">
              <span v-show="!isCollapsed" class="nav-label">{{ item.label }}</span>
            </Transition>
            <span v-if="item.badge && !isCollapsed" class="nav-badge">{{ item.badge }}</span>
          </router-link>
        </div>
      </nav>

      <!-- 折叠按钮 -->
      <div class="sidebar-toggle" @click="isCollapsed = !isCollapsed">
        <img :src="isCollapsed ? getIcon('chevrons-right') : getIcon('chevrons-left')" class="toggle-icon" />
      </div>
    </aside>

    <!-- 主内容区 -->
    <div class="main-area">
      <!-- 顶栏 -->
      <header class="topbar">
        <div class="topbar-left">
          <h2 class="page-title">{{ currentPageTitle }}</h2>
        </div>
        <div class="topbar-right">
          <!-- 通知铃铛 -->
          <div class="topbar-icon-btn" @click="$router.push('/notification')">
            <img :src="getIcon('bell')" class="topbar-icon" />
            <span v-if="unreadCount > 0" class="notification-dot">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </div>

          <!-- 用户下拉 -->
          <el-dropdown trigger="click" @command="handleUserCommand">
            <div class="user-dropdown">
              <div class="user-avatar">
                <img v-if="user.avatar" :src="avatarUrl" class="avatar-img" />
                <span v-else class="avatar-placeholder">{{ user.name?.charAt(0) || 'U' }}</span>
              </div>
              <span class="user-name">{{ user.name || '用户' }}</span>
              <img :src="getIcon('chevron-down')" class="dropdown-arrow" />
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <img :src="getIcon('user')" class="menu-icon" /> 个人信息
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <img :src="getIcon('log-out')" class="menu-icon" /> 退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <!-- 页面内容 -->
      <main class="page-content">
        <router-view v-slot="{ Component }">
          <Transition name="fade-slide" mode="out-in">
            <component :is="Component" />
          </Transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, provide } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

const router = useRouter()
const route = useRoute()
const isCollapsed = ref(false)
const unreadCount = ref(0)

const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))
const currentPath = computed(() => '/' + (route.path.split('/')[1] || 'home'))
const currentPageTitle = computed(() => route.meta?.title || '首页')
const avatarUrl = computed(() => {
  if (!user.value.avatar) return ''
  return import.meta.env.VITE_BASE_URL + '/api/file/download/' + user.value.avatar
})

function getIcon(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}

// 菜单配置
const allMenuGroups = [
  {
    label: '概览',
    items: [
      { path: '/home', icon: 'home', label: '首页', roles: ['EMPLOYEE', 'ADMIN', 'SUPER_ADMIN'] },
    ]
  },
  {
    label: '培训学习',
    items: [
      { path: '/course-center', icon: 'compass', label: '课程中心', roles: ['EMPLOYEE'] },
      { path: '/my-courses', icon: 'book-open', label: '我的课程', roles: ['EMPLOYEE'] },
      { path: '/my-leave', icon: 'calendar', label: '我的请假', roles: ['EMPLOYEE'] },
      { path: '/my-absence', icon: 'alert-circle', label: '我的考勤', roles: ['EMPLOYEE'] },
    ]
  },
  {
    label: '业务管理',
    items: [
      { path: '/employee', icon: 'users', label: '员工管理', roles: ['ADMIN', 'SUPER_ADMIN'] },
      { path: '/course', icon: 'book', label: '课程管理', roles: ['ADMIN', 'SUPER_ADMIN'] },
      { path: '/enrollment', icon: 'list', label: '选课管理', roles: ['ADMIN', 'SUPER_ADMIN'] },
      { path: '/leave-approve', icon: 'clipboard', label: '请假审批', roles: ['ADMIN', 'SUPER_ADMIN'] },
      { path: '/absence', icon: 'alert-circle', label: '缺勤管理', roles: ['ADMIN', 'SUPER_ADMIN'] },
    ]
  },
  {
    label: '公共服务',
    items: [
      { path: '/notification', icon: 'bell', label: '通知中心', roles: ['EMPLOYEE', 'ADMIN', 'SUPER_ADMIN'] },
      { path: '/training-file', icon: 'folder', label: '培训资料', roles: ['EMPLOYEE', 'ADMIN', 'SUPER_ADMIN'] },
      { path: '/profile', icon: 'user', label: '个人信息', roles: ['EMPLOYEE', 'ADMIN', 'SUPER_ADMIN'] },
    ]
  },
  {
    label: '系统管理',
    items: [
      { path: '/admin-manage', icon: 'shield', label: '管理员管理', roles: ['SUPER_ADMIN'] },
      { path: '/db-backup', icon: 'database', label: '数据库备份', roles: ['SUPER_ADMIN'] },
    ]
  }
]

const visibleMenuGroups = computed(() => {
  const role = user.value.role
  return allMenuGroups
    .map(group => ({
      ...group,
      items: group.items.filter(item => item.roles.includes(role))
    }))
    .filter(group => group.items.length > 0)
})

function handleUserCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning'
    }).then(async () => {
      try {
        await request.post('/api/auth/logout')
      } catch (e) { /* ignore */ }
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      ElMessage.success('已退出登录')
      router.push('/login')
    }).catch(() => {})
  }
}

// 获取未读通知数
async function fetchUnread() {
  try {
    const res = await request.get('/api/notification/unread-count')
    if (res.code === 200) {
      unreadCount.value = res.data || 0
    }
  } catch (e) { /* ignore */ }
}

provide('refreshUnread', fetchUnread)

onMounted(() => {
  fetchUnread()
})
</script>

<style scoped>
/* ========== 整体布局 ========== */
.layout {
  display: flex;
  height: 100vh;
  background: #f1f5f9;
}

/* ========== 侧边栏 ========== */
.sidebar {
  width: 240px;
  background: #fff;
  display: flex;
  flex-direction: column;
  border-right: 1px solid #e2e8f0;
  transition: width 0.3s ease;
  position: relative;
  z-index: 10;
  flex-shrink: 0;
}
.sidebar.collapsed {
  width: 72px;
}

.sidebar-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 20px 16px;
  cursor: pointer;
  overflow: hidden;
  white-space: nowrap;
}
.logo-img {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}
.logo-text {
  font-size: 15px;
  font-weight: 700;
  color: #6366f1;
}

/* ========== 导航 ========== */
.sidebar-nav {
  flex: 1;
  overflow-y: auto;
  padding: 0 12px;
}
.nav-group {
  margin-bottom: 8px;
}
.nav-group-label {
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  padding: 12px 12px 6px;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  color: #64748b;
  font-size: 14px;
  font-weight: 500;
  transition: all 0.2s ease;
  text-decoration: none;
  margin-bottom: 2px;
  position: relative;
  overflow: hidden;
  white-space: nowrap;
}
.nav-item:hover {
  background: #f1f5f9;
  color: #475569;
}
.nav-item.active {
  background: #eef2ff;
  color: #6366f1;
}
.nav-icon {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  opacity: 0.6;
}
.nav-item.active .nav-icon {
  opacity: 1;
}
.nav-label {
  flex: 1;
}
.nav-badge {
  background: #ef4444;
  color: #fff;
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 10px;
  font-weight: 600;
}

/* 折叠按钮 */
.sidebar-toggle {
  padding: 14px;
  display: flex;
  justify-content: center;
  cursor: pointer;
  border-top: 1px solid #f1f5f9;
}
.toggle-icon {
  width: 18px;
  height: 18px;
  opacity: 0.5;
  transition: opacity 0.2s;
}
.sidebar-toggle:hover .toggle-icon {
  opacity: 1;
}

/* ========== 主内容区 ========== */
.main-area {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* 顶栏 */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
  height: 64px;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
  flex-shrink: 0;
}
.page-title {
  font-size: 18px;
  font-weight: 600;
  color: #1e293b;
}
.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

/* 铃铛 */
.topbar-icon-btn {
  position: relative;
  width: 38px;
  height: 38px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
}
.topbar-icon-btn:hover {
  background: #f1f5f9;
}
.topbar-icon {
  width: 20px;
  height: 20px;
  opacity: 0.6;
}
.notification-dot {
  position: absolute;
  top: 4px;
  right: 2px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
  padding: 1px 5px;
  border-radius: 10px;
  font-weight: 600;
  line-height: 1.2;
}

/* 用户下拉 */
.user-dropdown {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  padding: 6px 10px;
  border-radius: 10px;
  transition: background 0.2s;
}
.user-dropdown:hover {
  background: #f1f5f9;
}
.user-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  overflow: hidden;
  flex-shrink: 0;
}
.avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.avatar-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, #0ea5e9, #10b981);
  color: #fff;
  font-weight: 600;
  font-size: 14px;
}
.user-name {
  font-size: 14px;
  font-weight: 500;
  color: #334155;
}
.dropdown-arrow {
  width: 14px;
  height: 14px;
  opacity: 0.4;
}

.menu-icon {
  width: 16px;
  height: 16px;
  margin-right: 6px;
  opacity: 0.6;
  vertical-align: -2px;
}

/* ========== 页面内容 ========== */
.page-content {
  flex: 1;
  overflow-y: auto;
  padding: 24px 28px;
}

/* ========== 动画 ========== */
.fade-enter-active, .fade-leave-active {
  transition: opacity 0.2s ease;
}
.fade-enter-from, .fade-leave-to {
  opacity: 0;
}
.fade-slide-enter-active, .fade-slide-leave-active {
  transition: all 0.25s ease;
}
.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(10px);
}
.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}
</style>
