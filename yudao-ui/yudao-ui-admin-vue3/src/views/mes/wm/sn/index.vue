<template>
  <ContentWrap>
    <!-- 搜尋工作列 -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="68px"
    >
      <el-form-item label="SN 碼" prop="snCode">
        <el-input
          v-model="queryParams.snCode"
          placeholder="請輸入 SN 碼"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="物料ID" prop="itemId">
        <el-input
          v-model="queryParams.itemId"
          placeholder="請輸入物料ID"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="批次號" prop="batchCode">
        <el-input
          v-model="queryParams.batchCode"
          placeholder="請輸入批次號"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="建立時間" prop="createTime">
        <el-date-picker
          v-model="queryParams.createTime"
          value-format="YYYY-MM-DD HH:mm:ss"
          type="daterange"
          start-placeholder="開始日期"
          end-placeholder="結束日期"
          :default-time="[new Date('1 00:00:00'), new Date('1 23:59:59')]"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button @click="handleQuery"><Icon icon="ep:search" class="mr-5px" /> 搜尋</el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" /> 重設</el-button>
        <el-button
          type="primary"
          plain
          @click="openForm()"
          v-hasPermi="['mes:wm-sn:create']"
        >
          <Icon icon="ep:plus" class="mr-5px" /> 生成 SN 碼
        </el-button>
        <el-button
          type="success"
          plain
          @click="handleExport"
          :loading="exportLoading"
          v-hasPermi="['mes:wm-sn:export']"
        >
          <Icon icon="ep:download" class="mr-5px" /> 匯出
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <!-- 列表 -->
  <ContentWrap>
    <el-table v-loading="loading" :data="list" stripe>
      <el-table-column label="SN 碼" align="center" prop="snCode" min-width="180" />
      <el-table-column label="物料編碼" align="center" prop="itemCode" min-width="120" />
      <el-table-column label="物料名稱" align="center" prop="itemName" min-width="150" />
      <el-table-column label="規格型號" align="center" prop="specification" min-width="120" />
      <el-table-column label="批次號" align="center" prop="batchCode" min-width="120" />
      <el-table-column
        label="生成時間"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="180px"
      />
      <el-table-column label="操作" align="center" width="120" fixed="right">
        <template #default="scope">
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['mes:wm-sn:delete']"
          >
            刪除
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <!-- 分頁 -->
    <Pagination
      :total="total"
      v-model:page="queryParams.pageNo"
      v-model:limit="queryParams.pageSize"
      @pagination="getList"
    />
  </ContentWrap>

  <!-- 生成對話方塊 -->
  <el-dialog :title="'生成 SN 碼'" v-model="dialogVisible" width="600px">
    <el-form ref="formRef" :model="formData" :rules="formRules" label-width="100px">
      <el-form-item label="物料ID" prop="itemId">
        <el-input-number v-model="formData.itemId" :min="1" controls-position="right" class="!w-full" />
      </el-form-item>
      <el-form-item label="批次號" prop="batchCode">
        <el-input v-model="formData.batchCode" placeholder="請輸入批次號" maxlength="100" />
      </el-form-item>
      <el-form-item label="生成數量" prop="snNum">
        <el-input-number v-model="formData.snNum" :min="1" :max="1000" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" @click="submitForm" :loading="formLoading">確定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { dateFormatter } from '@/utils/formatTime'
import { WmSnApi, WmSnVO, WmSnGenerateVO } from '@/api/mes/wm/sn'

defineOptions({ name: 'MesWmSn' })

const message = useMessage()
const { t } = useI18n()

const loading = ref(true)
const list = ref<WmSnVO[]>([])
const total = ref(0)
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  snCode: undefined,
  itemId: undefined,
  batchCode: undefined,
  createTime: []
})
const queryFormRef = ref()
const exportLoading = ref(false)

/** 查詢列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await WmSnApi.getSnPage(queryParams)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

/** 搜尋按鈕操作 */
const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

/** 重設按鈕操作 */
const resetQuery = () => {
  queryFormRef.value.resetFields()
  handleQuery()
}

/** 生成對話方塊 */
const dialogVisible = ref(false)
const formLoading = ref(false)
const formData = ref<WmSnGenerateVO>({
  itemId: undefined,
  batchCode: undefined,
  workOrderId: undefined,
  snNum: 100
})
const formRules = reactive({
  itemId: [{ required: true, message: '物料不能為空', trigger: 'change' }],
  snNum: [{ required: true, message: '生成數量不能為空', trigger: 'blur' }]
})
const formRef = ref()

/** 開啟生成對話方塊 */
const openForm = () => {
  dialogVisible.value = true
  resetForm()
}

/** 重設表單 */
const resetForm = () => {
  formData.value = {
    itemId: undefined,
    batchCode: undefined,
    workOrderId: undefined,
    snNum: 100
  }
  formRef.value?.resetFields()
}

/** 提交表單 */
const submitForm = async () => {
  await formRef.value.validate()
  formLoading.value = true
  try {
    await WmSnApi.generateSnCodes(formData.value)
    message.success('生成成功')
    dialogVisible.value = false
    await getList()
  } finally {
    formLoading.value = false
  }
}

/** 刪除按鈕操作 */
const handleDelete = async (id: number) => {
  try {
    await message.delConfirm()
    await WmSnApi.deleteSnBatch(String(id))
    message.success('刪除成功')
    await getList()
  } catch {}
}

/** 匯出按鈕操作 */
const handleExport = async () => {
  try {
    await message.exportConfirm()
    exportLoading.value = true
    await WmSnApi.exportSnExcel(queryParams)
  } catch {
  } finally {
    exportLoading.value = false
  }
}

onMounted(() => {
  getList()
})
</script>
