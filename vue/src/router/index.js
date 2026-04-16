import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'Layout',
      component: () => import('@/web/Layout.vue'),
      redirect: '/home',
      children: [
        { path: 'home', name: 'Home', component: () => import('@/web/Home.vue'), meta: { title: '首页' } },
        { path: 'profile', name: 'Profile', component: () => import('@/web/Profile.vue'), meta: { title: '个人信息' } },
        // —— 管理员页面 ——
        { path: 'employee', name: 'Employee', component: () => import('@/web/Employee.vue'), meta: { title: '员工管理', roles: ['ADMIN', 'SUPER_ADMIN'] } },
        { path: 'course', name: 'Course', component: () => import('@/web/Course.vue'), meta: { title: '课程管理', roles: ['ADMIN', 'SUPER_ADMIN'] } },
        { path: 'enrollment', name: 'EnrollmentManage', component: () => import('@/web/EnrollmentManage.vue'), meta: { title: '选课管理', roles: ['ADMIN', 'SUPER_ADMIN'] } },
        { path: 'leave-approve', name: 'LeaveApprove', component: () => import('@/web/LeaveRequest.vue'), meta: { title: '请假审批', roles: ['ADMIN', 'SUPER_ADMIN'] } },
        { path: 'absence', name: 'Absence', component: () => import('@/web/AbsenceRecord.vue'), meta: { title: '缺勤管理', roles: ['ADMIN', 'SUPER_ADMIN'] } },
        // —— 员工页面 ——
        { path: 'my-courses', name: 'MyCourses', component: () => import('@/web/MyCourses.vue'), meta: { title: '我的课程', roles: ['EMPLOYEE'] } },
        { path: 'course-center', name: 'CourseCenter', component: () => import('@/web/CourseCenter.vue'), meta: { title: '课程中心', roles: ['EMPLOYEE'] } },
        { path: 'my-leave', name: 'MyLeave', component: () => import('@/web/LeaveRequest.vue'), meta: { title: '我的请假', roles: ['EMPLOYEE'] } },
        { path: 'my-absence', name: 'MyAbsence', component: () => import('@/web/MyAbsence.vue'), meta: { title: '我的考勤', roles: ['EMPLOYEE'] } },
        // —— 公共页面 ——
        { path: 'notification', name: 'Notification', component: () => import('@/web/Notification.vue'), meta: { title: '通知中心' } },
        { path: 'training-file', name: 'TrainingFile', component: () => import('@/web/TrainingFile.vue'), meta: { title: '培训资料' } },
        // —— 超级管理员页面 ——
        { path: 'admin-manage', name: 'AdminManage', component: () => import('@/web/AdminManage.vue'), meta: { title: '管理员管理', roles: ['SUPER_ADMIN'] } },
        { path: 'db-backup', name: 'DatabaseBackup', component: () => import('@/web/DatabaseBackup.vue'), meta: { title: '数据库备份', roles: ['SUPER_ADMIN'] } },
      ]
    },
    { path: '/login', name: 'Login', component: () => import('@/web/Login.vue') },
    { path: '/reset', name: 'Reset', component: () => import('@/web/Reset.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/home' }
  ]
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  // 无需登录的页面
  if (to.path === '/login' || to.path === '/reset') {
    next()
    return
  }
  // 未登录 → 跳转登录
  if (!token) {
    next('/login')
    return
  }
  // 角色鉴权
  const user = JSON.parse(localStorage.getItem('user') || '{}')
  const requiredRoles = to.meta?.roles
  if (requiredRoles && !requiredRoles.includes(user.role)) {
    next('/home')
    return
  }
  next()
})

export default router
