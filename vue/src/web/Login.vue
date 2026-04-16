<template>
  <div class="login-container">
    <!-- 左侧表单区 -->
    <div class="login-left">
      <div class="login-brand">
        <img src="@/images/transparent-icon.png" alt="logo" class="brand-logo" />
        <span class="brand-name">银行员工培训管理系统</span>
      </div>

      <div class="login-form-wrapper">
        <h1 class="login-title">欢迎回来</h1>
        <p class="login-subtitle">请登录您的账号以继续</p>

        <!-- 角色切换 -->
        <div class="role-switch">
          <div class="role-option" :class="{ active: role === 'EMPLOYEE' }" @click="switchRole('EMPLOYEE')">
            <img src="@/icons/briefcase.svg" class="role-icon" />
            <span>员工登录</span>
          </div>
          <div class="role-option" :class="{ active: role === 'ADMIN' }" @click="switchRole('ADMIN')">
            <img src="@/icons/shield.svg" class="role-icon" />
            <span>管理员登录</span>
          </div>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入工号" size="large" prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" placeholder="请输入密码" size="large" prefix-icon="Lock" type="password" show-password />
          </el-form-item>

          <div class="login-options">
            <el-checkbox v-model="rememberMe">记住登录</el-checkbox>
            <router-link to="/reset" class="forgot-link">忘记密码？</router-link>
          </div>

          <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
            登 录
          </el-button>
        </el-form>
      </div>
    </div>

    <!-- 右侧插画区 -->
    <div class="login-right">
      <Transition name="illustration-fade" mode="out-in">
        <img :src="illustrationSrc" :key="role" class="login-illustration" />
      </Transition>
      <div class="login-right-text">
        <Transition name="illustration-fade" mode="out-in">
          <div :key="role">
            <h2>{{ role === 'EMPLOYEE' ? '员工学习平台' : '后台管理中心' }}</h2>
            <p>{{ role === 'EMPLOYEE' ? '随时随地参与培训，提升专业技能' : '高效管理员工培训与运营' }}</p>
          </div>
        </Transition>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import employeeSvg from '@/images/employee-login.svg'
import adminSvg from '@/images/admin-login.svg'

const router = useRouter()
const formRef = ref(null)
const loading = ref(false)
const rememberMe = ref(false)

const role = ref('EMPLOYEE')
const form = ref({
  username: '',
  password: ''
})

const rules = {
  username: [{ required: true, message: '请输入工号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const illustrationSrc = computed(() => role.value === 'EMPLOYEE' ? employeeSvg : adminSvg)

function switchRole(r) {
  role.value = r
}

function handleLogin() {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const res = await request.post('/api/auth/login', {
        username: form.value.username,
        password: form.value.password,
        role: role.value
      })
      if (res.code === 200) {
        localStorage.setItem('token', res.data.token)
        localStorage.setItem('user', JSON.stringify(res.data.user))
        ElMessage.success('登录成功')
        router.push('/home')
      } else {
        ElMessage.error(res.msg || '登录失败')
      }
    } catch (e) {
      // 拦截器已处理
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-container {
  display: flex;
  height: 100vh;
  background: #f8fafc;
}

/* ========== 左侧 ========== */
.login-left {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 60px 80px;
  max-width: 520px;
  min-width: 420px;
}
.login-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 48px;
}
.brand-logo {
  width: 36px;
  height: 36px;
}
.brand-name {
  font-size: 18px;
  font-weight: 700;
  color: #6366f1;
}
.login-title {
  font-size: 28px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 6px;
}
.login-subtitle {
  font-size: 14px;
  color: #94a3b8;
  margin-bottom: 32px;
}

/* 角色切换 */
.role-switch {
  display: flex;
  gap: 12px;
  margin-bottom: 28px;
}
.role-option {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 12px;
  border: 2px solid #e2e8f0;
  border-radius: 12px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  transition: all 0.3s ease;
  background: #fff;
}
.role-option:hover {
  border-color: #c7d2fe;
  color: #6366f1;
}
.role-option.active {
  border-color: #6366f1;
  background: #eef2ff;
  color: #6366f1;
}
.role-icon {
  width: 18px;
  height: 18px;
  opacity: 0.7;
}
.role-option.active .role-icon {
  opacity: 1;
}

/* 表单 */
.login-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
}
.forgot-link {
  font-size: 13px;
  color: #6366f1;
  transition: color 0.2s;
}
.forgot-link:hover {
  color: #4f46e5;
}
.login-btn {
  width: 100%;
  height: 46px;
  border-radius: 10px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 4px;
}

/* ========== 右侧 ========== */
.login-right {
  flex: 1.2;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #0ea5e9 0%, #818cf8 50%, #10b981 100%);
  border-radius: 24px 0 0 24px;
  position: relative;
  overflow: hidden;
  padding: 40px;
}
.login-illustration {
  width: 70%;
  max-width: 440px;
  height: auto;
  filter: drop-shadow(0 20px 40px rgba(0, 0, 0, 0.15));
}
.login-right-text {
  text-align: center;
  margin-top: 32px;
  color: #fff;
}
.login-right-text h2 {
  font-size: 22px;
  font-weight: 700;
  margin-bottom: 8px;
}
.login-right-text p {
  font-size: 14px;
  opacity: 0.85;
}

/* 插画切换动画 */
.illustration-fade-enter-active,
.illustration-fade-leave-active {
  transition: all 0.4s ease;
}
.illustration-fade-enter-from {
  opacity: 0;
  transform: translateX(30px);
}
.illustration-fade-leave-to {
  opacity: 0;
  transform: translateX(-30px);
}

/* ========== 响应式 ========== */
@media (max-width: 900px) {
  .login-right {
    display: none;
  }
  .login-left {
    max-width: 100%;
    min-width: 100%;
    padding: 40px;
  }
}
</style>
