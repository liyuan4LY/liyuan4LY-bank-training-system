<template>
  <div class="reset-page">
    <div class="reset-card">
      <div class="reset-header">
        <img src="@/images/transparent-icon.png" alt="logo" class="logo" />
        <h2>重置密码</h2>
        <p class="subtitle">通过短信验证码重置您的登录密码</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="0">
        <!-- 步骤 1：填写账号信息并发送验证码 -->
        <template v-if="step === 1">
          <el-form-item prop="role">
            <el-radio-group v-model="form.role" class="role-group">
              <el-radio-button value="EMPLOYEE">员工</el-radio-button>
              <el-radio-button value="ADMIN">管理员</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入工号" size="large" />
          </el-form-item>
          <el-button type="primary" class="full-btn" size="large" :loading="sendingCode" @click="handleSendCode">
            发送验证码
          </el-button>
          <p v-if="codeSentMsg" class="code-msg">{{ codeSentMsg }}</p>
        </template>

        <!-- 步骤 2：输入验证码和新密码 -->
        <template v-if="step === 2">
          <el-alert :title="`验证码已发送: ${codeSentMsg}`" type="success" :closable="false" style="margin-bottom:16px" />
          <el-form-item prop="code">
            <el-input v-model="form.code" placeholder="请输入短信验证码" size="large" maxlength="6" />
          </el-form-item>
          <el-form-item prop="newPassword">
            <el-input v-model="form.newPassword" type="password" show-password placeholder="请输入新密码（8-16位，至少两种字符类型）" size="large" />
          </el-form-item>
          <el-form-item prop="confirmPassword">
            <el-input v-model="form.confirmPassword" type="password" show-password placeholder="确认新密码" size="large" />
          </el-form-item>
          <el-button type="primary" class="full-btn" size="large" :loading="resetting" @click="handleReset">
            重置密码
          </el-button>
          <el-button class="full-btn" size="large" style="margin-top:8px" @click="step = 1">返回上一步</el-button>
        </template>
      </el-form>

      <div class="back-link">
        <router-link to="/login">← 返回登录</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const router = useRouter()
const formRef = ref(null)
const step = ref(1)
const sendingCode = ref(false)
const resetting = ref(false)
const codeSentMsg = ref('')

const form = reactive({
  username: '',
  role: 'EMPLOYEE',
  code: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirm = (rule, value, callback) => {
  if (value !== form.newPassword) callback(new Error('两次密码不一致'))
  else callback()
}

const validatePassword = (rule, value, callback) => {
  if (!value) return callback(new Error('请输入新密码'))
  if (value.length < 8 || value.length > 16) return callback(new Error('密码长度必须为8-16位'))
  let types = 0
  if (/[0-9]/.test(value)) types++
  if (/[A-Z]/.test(value)) types++
  if (/[a-z]/.test(value)) types++
  if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>/?~`]/.test(value)) types++
  if (types < 2) return callback(new Error('密码至少包含数字、大写字母、小写字母、特殊字符中的两种'))
  callback()
}

const rules = {
  username: [{ required: true, message: '请输入工号', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { validator: validatePassword, trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
}

async function handleSendCode() {
  await formRef.value?.validateField(['username', 'role'])
  sendingCode.value = true
  try {
    const res = await request.post('/api/auth/send-code', { username: form.username, role: form.role })
    if (res.code === 200) {
      codeSentMsg.value = res.data || res.msg
      step.value = 2
    } else {
      ElMessage.error(res.msg || '发送失败')
    }
  } finally {
    sendingCode.value = false
  }
}

async function handleReset() {
  await formRef.value?.validateField(['code', 'newPassword', 'confirmPassword'])
  resetting.value = true
  try {
    const res = await request.post('/api/auth/reset-password', {
      username: form.username,
      role: form.role,
      code: form.code,
      newPassword: form.newPassword,
    })
    if (res.code === 200) {
      ElMessage.success('密码重置成功，请使用新密码登录')
      setTimeout(() => router.push('/login'), 1500)
    } else {
      ElMessage.error(res.msg || '重置失败')
    }
  } finally {
    resetting.value = false
  }
}
</script>

<style scoped>
.reset-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #5B4CE0 0%, #7C6AF2 50%, #a78bfa 100%);
}
.reset-card {
  width: 420px;
  background: #fff;
  border-radius: 20px;
  padding: 40px 36px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.15);
}
.reset-header {
  text-align: center;
  margin-bottom: 28px;
}
.logo {
  width: 48px;
  height: 48px;
  margin-bottom: 12px;
}
.reset-header h2 {
  margin: 0 0 6px;
  font-size: 22px;
  color: #1a1a2e;
}
.subtitle {
  font-size: 13px;
  color: #999;
  margin: 0;
}
.full-btn {
  width: 100%;
  margin-left: 0;
}
.role-group {
  width: 100%;
  display: flex;
}
.role-group :deep(.el-radio-button) {
  flex: 1;
}
.role-group :deep(.el-radio-button__inner) {
  width: 100%;
}
.code-msg {
  text-align: center;
  font-size: 13px;
  color: #5B4CE0;
  margin-top: 12px;
}
.back-link {
  text-align: center;
  margin-top: 20px;
}
.back-link a {
  color: #5B4CE0;
  text-decoration: none;
  font-size: 14px;
}
.back-link a:hover {
  text-decoration: underline;
}
</style>
