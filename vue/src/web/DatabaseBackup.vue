<template>
  <div class="page-container">
    <div class="card">
      <h3 class="section-title">数据库备份</h3>
      <p class="section-desc">管理数据库自动备份设置，并可手动触发备份。</p>

      <el-descriptions :column="1" border style="max-width: 500px; margin-top: 20px" v-loading="loadingStatus">
        <el-descriptions-item label="自动备份">
          <el-switch v-model="settings.enabled" @change="saveSettings" />
        </el-descriptions-item>
        <el-descriptions-item label="备份间隔（天）">
          <el-input-number v-model="settings.intervalDays" :min="1" :max="90" @change="saveSettings" />
        </el-descriptions-item>
        <el-descriptions-item label="上次备份时间">
          {{ settings.lastBackupTime || '从未备份' }}
        </el-descriptions-item>
      </el-descriptions>
    </div>

    <div class="card" style="margin-top: 20px">
      <h3 class="section-title">手动备份</h3>
      <p class="section-desc">立即执行一次数据库备份，备份文件将保存到服务器的 db-backup 目录。</p>
      <el-button type="primary" :loading="backing" @click="handleManualBackup" style="margin-top: 12px">
        <img v-if="!backing" :src="icon('database')" class="btn-icon" /> 立即备份
      </el-button>
      <el-alert v-if="backupResult" :title="backupResult.msg" :type="backupResult.ok ? 'success' : 'error'" show-icon closable style="margin-top: 16px" />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

function icon(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}

const loadingStatus = ref(false)
const settings = reactive({ enabled: false, intervalDays: 1, lastBackupTime: '' })

async function loadStatus() {
  loadingStatus.value = true
  try {
    const res = await request.get('/api/database-backup/status')
    if (res.code === 200) {
      settings.enabled = !!res.data.enabled
      settings.intervalDays = res.data.intervalDays || 1
      settings.lastBackupTime = res.data.lastBackupTime || ''
    }
  } finally {
    loadingStatus.value = false
  }
}

async function saveSettings() {
  const res = await request.put('/api/database-backup/settings', {
    enabled: settings.enabled,
    intervalDays: settings.intervalDays
  })
  if (res.code === 200) ElMessage.success('配置已保存')
}

const backing = ref(false)
const backupResult = ref(null)

async function handleManualBackup() {
  backing.value = true
  backupResult.value = null
  try {
    const res = await request.post('/api/database-backup/manual')
    backupResult.value = { ok: res.code === 200, msg: res.code === 200 ? '备份成功！' : (res.msg || '备份失败') }
    if (res.code === 200) loadStatus()
  } catch (e) {
    backupResult.value = { ok: false, msg: '备份请求失败' }
  } finally {
    backing.value = false
  }
}

onMounted(() => loadStatus())
</script>

<style scoped>
.section-title {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0 0 4px;
}
.section-desc {
  font-size: 13px;
  color: #888;
  margin: 0;
}
.btn-icon {
  width: 14px;
  height: 14px;
  margin-right: 4px;
  vertical-align: middle;
  filter: brightness(0) invert(1);
}
</style>
