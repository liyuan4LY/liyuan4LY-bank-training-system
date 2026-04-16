<template>
  <div class="profile-page">
    <div class="profile-header card">
      <div class="profile-avatar-section">
        <div class="profile-avatar">
          <img v-if="userInfo.avatar" :src="avatarUrl" class="avatar-img" />
          <span v-else class="avatar-placeholder">{{ userInfo.name?.charAt(0) || 'U' }}</span>
        </div>
        <div class="profile-meta">
          <h2>{{ userInfo.name || '—' }}</h2>
          <p>{{ roleLabel }} · 工号: {{ userInfo.username || '—' }}</p>
        </div>
      </div>
    </div>

    <div class="profile-form card">
      <div class="card-header">
        <h3>个人资料</h3>
        <el-button v-if="!editing" type="primary" plain size="small" @click="editing = true">编辑</el-button>
        <div v-else class="card-header-actions">
          <el-button size="small" @click="cancelEdit">取消</el-button>
          <el-button type="primary" size="small" :loading="saving" @click="saveProfile">保存</el-button>
        </div>
      </div>

      <el-form :model="form" label-width="80px" class="detail-form">
        <el-row :gutter="24">
          <el-col :span="12">
            <el-form-item label="姓名">
              <el-input v-model="form.name" :disabled="!editing" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工号">
              <el-input v-model="form.username" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号">
              <el-input v-model="form.phone" :disabled="!editing" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.email" :disabled="!editing" />
            </el-form-item>
          </el-col>
          <el-col :span="12" v-if="isEmployee">
            <el-form-item label="部门">
              <el-input v-model="form.department" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12" v-if="isEmployee">
            <el-form-item label="职位">
              <el-input v-model="form.position" disabled />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </div>

    <!-- 修改密码 -->
    <div class="profile-form card">
      <div class="card-header">
        <h3>修改密码</h3>
      </div>
      <el-form :model="pwdForm" :rules="pwdRules" ref="pwdRef" label-width="100px" style="max-width: 480px;">
        <el-form-item label="当前密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="changingPwd" @click="changePassword">更新密码</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

const router = useRouter()

const userInfo = ref({})
const editing = ref(false)
const saving = ref(false)
const form = ref({})
const changingPwd = ref(false)
const pwdRef = ref(null)

const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))
const isEmployee = computed(() => user.value.role === 'EMPLOYEE')
const roleLabel = computed(() => {
  const map = { EMPLOYEE: '员工', ADMIN: '管理员', SUPER_ADMIN: '超级管理员' }
  return map[user.value.role] || '用户'
})
const avatarUrl = computed(() => {
  if (!userInfo.value.avatar) return ''
  return import.meta.env.VITE_BASE_URL + '/api/file/download/' + userInfo.value.avatar
})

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

const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { validator: validatePassword, trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    { validator: (r, v, cb) => v !== pwdForm.newPassword ? cb(new Error('两次密码不一致')) : cb(), trigger: 'blur' }
  ]
}

async function fetchProfile() {
  const res = await request.get('/api/auth/me')
  if (res.code === 200) {
    userInfo.value = res.data
    form.value = { ...res.data }
  }
}

function cancelEdit() {
  form.value = { ...userInfo.value }
  editing.value = false
}

async function saveProfile() {
  // 前端校验
  if (form.value.name && form.value.name.trim() === '') {
    return ElMessage.error('姓名不能为空')
  }
  if (form.value.phone && form.value.phone.trim() !== '' && !/^1[3-9]\d{9}$/.test(form.value.phone.trim())) {
    return ElMessage.error('手机号格式不正确')
  }
  if (form.value.email && form.value.email.trim() !== '' && !/^\S+@\S+\.\w{2,}$/.test(form.value.email.trim())) {
    return ElMessage.error('邮箱格式不正确')
  }
  saving.value = true
  try {
    const res = await request.put('/api/auth/me', {
      name: form.value.name,
      phone: form.value.phone,
      email: form.value.email
    })
    if (res.code === 200) {
      ElMessage.success('更新成功')
      editing.value = false
      // 更新 localStorage
      const u = JSON.parse(localStorage.getItem('user') || '{}')
      u.name = form.value.name
      u.phone = form.value.phone
      u.email = form.value.email
      localStorage.setItem('user', JSON.stringify(u))
      await fetchProfile()
    } else {
      ElMessage.error(res.msg || '更新失败')
    }
  } finally {
    saving.value = false
  }
}

async function changePassword() {
  await pwdRef.value.validate()
  changingPwd.value = true
  try {
    const res = await request.put('/api/auth/change-password', {
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword
    })
    if (res.code === 200) {
      ElMessage.success('密码修改成功，请重新登录')
      pwdForm.oldPassword = ''
      pwdForm.newPassword = ''
      pwdForm.confirmPassword = ''
      // 自动退出登录
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      setTimeout(() => router.push('/login'), 1500)
    } else {
      ElMessage.error(res.msg || '修改失败')
    }
  } finally {
    changingPwd.value = false
  }
}

onMounted(fetchProfile)
</script>

<style scoped>
.profile-page {
  max-width: 800px;
}
.card {
  background: #fff;
  border-radius: 14px;
  padding: 24px;
  margin-bottom: 20px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
}
.profile-avatar-section {
  display: flex;
  align-items: center;
  gap: 20px;
}
.profile-avatar {
  width: 72px;
  height: 72px;
  border-radius: 16px;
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
  font-weight: 700;
  font-size: 28px;
}
.profile-meta h2 {
  font-size: 20px;
  color: #1e293b;
  margin-bottom: 4px;
}
.profile-meta p {
  font-size: 14px;
  color: #94a3b8;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}
.card-header h3 {
  font-size: 16px;
  font-weight: 600;
  color: #334155;
}
.card-header-actions {
  display: flex;
  gap: 8px;
}
.detail-form {
  margin-top: 8px;
}
</style>
