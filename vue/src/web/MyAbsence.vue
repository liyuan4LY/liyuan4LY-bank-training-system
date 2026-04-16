<template>
  <div class="page-container">
    <div class="card">
      <div class="section-header">
        <h3 class="section-title">我的考勤记录</h3>
        <el-select v-model="typeFilter" placeholder="类型筛选" clearable size="big" style="width:120px" @change="load">
          <el-option label="迟到" value="LATE" />
          <el-option label="早退" value="EARLY" />
          <el-option label="旷工" value="ABSENT" />
          <el-option label="其他" value="OTHER" />
        </el-select>
      </div>

      <el-table :data="tableData" stripe v-loading="loading" empty-text="暂无考勤记录" @sort-change="handleSortChange" resizable>
        <el-table-column prop="absenceDate" label="日期" width="120" sortable="custom" />
        <el-table-column prop="absenceType" label="类型" width="90" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.absenceType)" size="small">{{ typeLabel(row.absenceType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="200" show-overflow-tooltip />
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="记录时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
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
import { ref, onMounted } from 'vue'
import request from '@/utils/request'

const typeFilter = ref('')
const sortBy = ref('')
const sortOrder = ref('')
const tableData = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

function typeLabel(t) {
  return { LATE: '迟到', EARLY: '早退', ABSENT: '旷工', OTHER: '其他' }[t] || t
}
function typeTag(t) {
  return { LATE: 'warning', EARLY: 'warning', ABSENT: 'danger', OTHER: 'info' }[t] || 'info'
}
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/api/absence-record/my-page', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        absenceType: typeFilter.value || undefined,
        sortBy: sortBy.value || undefined,
        sortOrder: sortOrder.value || undefined
      }
    })
    if (res.code === 200) {
      tableData.value = res.data?.list || []
      total.value = res.data?.total || 0
    }
  } finally {
    loading.value = false
  }
}

function handleSortChange({ prop, order }) {
  sortBy.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
  pageNum.value = 1
  load()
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
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
