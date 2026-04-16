<template>
  <div class="page-container">
    <!-- 搜索区 -->
    <div class="card search-bar">
      <el-row :gutter="16" align="middle">
        <el-col :span="5">
          <el-input v-model="query.title" placeholder="文件标题" clearable @keyup.enter="load" />
        </el-col>
        <el-col :span="5">
          <el-select v-model="query.category" placeholder="分类" clearable>
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.name" />
          </el-select>
        </el-col>
        <el-col :span="4">
          <el-select v-model="query.fileType" placeholder="文件类型" clearable>
            <el-option label="pdf" value="pdf" />
            <el-option label="word" value="word" />
            <el-option label="excel" value="excel" />
            <el-option label="ppt" value="ppt" />
            <el-option label="other" value="other" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="load">搜索</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 表格 -->
    <div class="card" style="margin-top: 20px;">
      <div class="table-toolbar" v-if="isAdmin">
        <el-button type="primary" @click="showUpload = true">
          <img :src="iconUrl('upload')" class="btn-icon" /> 上传文件
        </el-button>
        <el-button type="danger" :disabled="selectedIds.length === 0" @click="handleBatchDelete">
          批量删除 ({{ selectedIds.length }})
        </el-button>
      </div>

      <el-table :data="tableData" stripe @selection-change="onSelect" @sort-change="handleSortChange" v-loading="loading" resizable>
        <el-table-column v-if="isAdmin" type="selection" width="48" />
        <el-table-column prop="id" label="ID" width="60" sortable="custom" />
        <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="fileName" label="文件名" min-width="160" show-overflow-tooltip />
        <el-table-column prop="fileType" label="类型" width="80" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag size="small">{{ fileTypeLabel(row.fileType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="90" align="center" prop="fileSize" sortable="custom">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="110" sortable="custom" />
        <el-table-column prop="uploaderName" label="上传者" width="90" sortable="custom" />
        <el-table-column prop="downloadCount" label="下载" width="70" align="center" sortable="custom" />
        <el-table-column label="上传时间" width="170" prop="createTime" sortable="custom">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDownload(row)">下载</el-button>
            <template v-if="isAdmin">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="handleDeleteOne(row.id)">删除</el-button>
            </template>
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

    <!-- 分类管理卡片 -->
    <div class="card" style="margin-top: 20px;" v-if="isAdmin">
      <div class="section-header">
        <h3 class="section-title">分类管理</h3>
        <el-button type="primary" size="small" @click="openCategoryDialog(null)">新增分类</el-button>
      </div>
      <el-table :data="categories" stripe resizable>
        <el-table-column prop="name" label="分类名称" />
        <el-table-column prop="description" label="描述" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button link type="primary" @click="openCategoryDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDeleteCategory(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 上传对话框 -->
    <el-dialog v-model="showUpload" title="上传文件" width="500px" destroy-on-close>
      <el-form ref="uploadFormRef" :model="uploadForm" :rules="uploadRules" label-width="80px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="uploadForm.title" />
        </el-form-item>
        <el-form-item label="文件分类" prop="categoryId">
          <el-select v-model="uploadForm.categoryId" placeholder="请选择分类">
            <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="uploadForm.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="文件" prop="file">
          <el-upload
            ref="uploadRef"
            :auto-upload="false"
            :limit="1"
            :on-change="onFileChange"
            :on-remove="() => uploadForm.file = null"
          >
            <el-button type="primary">选择文件</el-button>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showUpload = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="handleUpload">上传</el-button>
      </template>
    </el-dialog>

    <!-- 编辑对话框 -->
    <el-dialog v-model="showEdit" title="编辑文件信息" width="500px" destroy-on-close>
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="editForm.title" />
        </el-form-item>
        <el-form-item label="文件分类">
          <el-select v-model="editForm.categoryId" placeholder="请选择分类">
            <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editForm.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="替换文件">
          <el-upload
            :auto-upload="false"
            :limit="1"
            :on-change="onEditFileChange"
            :on-remove="() => editForm.file = null"
          >
            <el-button size="small">选择新文件（可选）</el-button>
            <template #tip>
              <div class="el-upload__tip">不选则保留原文件</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" :loading="editing" @click="handleEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分类编辑对话框 -->
    <el-dialog v-model="catDialogVisible" :title="catForm.id ? '编辑分类' : '新增分类'" width="420px" destroy-on-close>
      <el-form :model="catForm" label-width="80px">
        <el-form-item label="名称">
          <el-input v-model="catForm.name" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="catForm.description" type="textarea" :rows="2" placeholder="可选" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="catForm.sortOrder" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleCategorySubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'

function iconUrl(name) {
  return new URL(`../icons/${name}.svg`, import.meta.url).href
}
function formatSize(bytes) {
  if (!bytes) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1048576) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1048576).toFixed(1) + ' MB'
}
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

const user = computed(() => JSON.parse(localStorage.getItem('user') || '{}'))
const isAdmin = computed(() => user.value.role === 'ADMIN' || user.value.role === 'SUPER_ADMIN')

function fileTypeLabel(type) {
  const map = { pdf: 'PDF', word: 'Word', excel: 'Excel', ppt: 'PPT', image: '图片', text: '文本', archive: '压缩包', video: '视频', other: '其他' }
  return map[type] || type || '其他'
}

// ---- 分类列表 ----
const categories = ref([])
async function loadCategories() {
  try {
    const res = await request.get('/api/training-category')
    if (res.code === 200) categories.value = res.data || []
  } catch {
    ElMessage.error('加载分类列表失败')
  }
}

// ---- 查询 ----
const query = reactive({ title: '', category: '', fileType: '' })
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const sortBy = ref('')
const sortOrder = ref('')

async function load() {
  loading.value = true
  try {
    const res = await request.get('/api/file/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, title: query.title, category: query.category, fileType: query.fileType, sortBy: sortBy.value, sortOrder: sortOrder.value }
    })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    } else {
      ElMessage.error(res.msg || '加载文件列表失败')
    }
  } catch {
    ElMessage.error('加载文件列表失败')
  } finally {
    loading.value = false
  }
}
function resetQuery() {
  Object.assign(query, { title: '', category: '', fileType: '' })
  sortBy.value = ''
  sortOrder.value = ''
  pageNum.value = 1
  load()
}
function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  load()
}

// ---- 选择 ----
const selectedIds = ref([])
function onSelect(rows) {
  selectedIds.value = rows.map(r => r.id)
}

// ---- 下载 ----
async function handleDownload(row) {
  try {
    const res = await request.get(`/api/file/download/${row.id}`, { responseType: 'blob' })
    const url = URL.createObjectURL(res)
    const a = document.createElement('a')
    a.href = url
    a.download = row.fileName || row.title || 'download'
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
  } catch {
    ElMessage.error('下载失败')
  }
}

// ---- 上传 ----
const showUpload = ref(false)
const uploading = ref(false)
const uploadFormRef = ref(null)
const uploadRef = ref(null)
const uploadForm = reactive({ title: '', categoryId: null, description: '', file: null })
const uploadRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
}

function onFileChange(file) {
  uploadForm.file = file.raw
}

async function handleUpload() {
  await uploadFormRef.value?.validate()
  if (!uploadForm.file) {
    ElMessage.warning('请选择文件')
    return
  }
  uploading.value = true
  try {
    const formData = new FormData()
    formData.append('file', uploadForm.file)
    formData.append('title', uploadForm.title)
    formData.append('categoryId', uploadForm.categoryId)
    if (uploadForm.description) formData.append('description', uploadForm.description)
    const res = await request.post('/api/file/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    if (res.code === 200) {
      ElMessage.success('上传成功')
      showUpload.value = false
      Object.assign(uploadForm, { title: '', categoryId: null, description: '', file: null })
      load()
    } else {
      ElMessage.error(res.msg || '上传失败')
    }
  } catch {
    ElMessage.error('上传请求失败')
  } finally {
    uploading.value = false
  }
}

// ---- 编辑 ----
const showEdit = ref(false)
const editing = ref(false)
const editForm = reactive({ id: null, title: '', categoryId: null, description: '', file: null })

function openEdit(row) {
  Object.assign(editForm, { id: row.id, title: row.title, categoryId: row.categoryId, description: row.description || '', file: null })
  showEdit.value = true
}

function onEditFileChange(file) {
  editForm.file = file.raw
}

async function handleEdit() {
  editing.value = true
  try {
    const formData = new FormData()
    formData.append('id', editForm.id)
    if (editForm.title) formData.append('title', editForm.title)
    if (editForm.categoryId) formData.append('categoryId', editForm.categoryId)
    if (editForm.description !== undefined) formData.append('description', editForm.description || '')
    if (editForm.file) formData.append('file', editForm.file)
    const res = await request.put('/api/file/update', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    if (res.code === 200) {
      ElMessage.success('更新成功')
      showEdit.value = false
      load()
    } else {
      ElMessage.error(res.msg || '更新失败')
    }
  } catch {
    ElMessage.error('更新请求失败')
  } finally {
    editing.value = false
  }
}

// ---- 删除 ----
async function handleDeleteOne(id) {
  try {
    await ElMessageBox.confirm('确认删除该文件？将同时删除服务器上的物理文件。', '提示', { type: 'warning' })
    const res = await request.delete('/api/file/batch', { data: { ids: [id] } })
    if (res.code === 200) { ElMessage.success('已删除'); load() }
    else { ElMessage.error(res.msg || '删除失败') }
  } catch (e) {
    if (e !== 'cancel') ElMessage.error('删除失败')
  }
}
async function handleBatchDelete() {
  try {
    await ElMessageBox.confirm(`确认删除选中的 ${selectedIds.value.length} 个文件？`, '批量删除', { type: 'warning' })
    const res = await request.delete('/api/file/batch', { data: { ids: selectedIds.value } })
    if (res.code === 200) { ElMessage.success('删除成功'); load() }
    else { ElMessage.error(res.msg || '删除失败') }
  } catch (e) {
    if (e !== 'cancel') ElMessage.error('批量删除失败')
  }
}

// ---- 分类管理 ----
const catDialogVisible = ref(false)
const catForm = reactive({ id: null, name: '', description: '', sortOrder: 0 })

function openCategoryDialog(row) {
  if (row) {
    Object.assign(catForm, { id: row.id, name: row.name, description: row.description || '', sortOrder: row.sortOrder || 0 })
  } else {
    Object.assign(catForm, { id: null, name: '', description: '', sortOrder: 0 })
  }
  catDialogVisible.value = true
}

async function handleCategorySubmit() {
  if (!catForm.name?.trim()) { ElMessage.error('分类名称不能为空'); return }
  try {
    const url = catForm.id ? `/api/training-category/${catForm.id}` : '/api/training-category'
    const method = catForm.id ? 'put' : 'post'
    const res = await request[method](url, { name: catForm.name.trim(), description: catForm.description, sortOrder: catForm.sortOrder })
    if (res.code === 200) {
      ElMessage.success(catForm.id ? '更新成功' : '新增成功')
      catDialogVisible.value = false
      loadCategories()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch {
    ElMessage.error('请求失败')
  }
}

async function handleDeleteCategory(id) {
  try {
    await ElMessageBox.confirm('确认删除该分类？', '提示', { type: 'warning' })
    const res = await request.delete(`/api/training-category/${id}`)
    if (res.code === 200) { ElMessage.success('删除成功'); loadCategories() }
    else { ElMessage.error(res.msg || '删除失败') }
  } catch (e) {
    if (e !== 'cancel') ElMessage.error('删除失败')
  }
}

onMounted(() => {
  loadCategories()
  load()
})
</script>

<style scoped>
.table-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.btn-icon {
  width: 14px;
  height: 14px;
  margin-right: 4px;
  vertical-align: middle;
  filter: brightness(0) invert(1);
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.section-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
}
</style>
