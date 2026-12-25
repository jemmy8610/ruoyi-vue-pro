import request from '@/config/axios'

// MES SN 碼 VO
export interface WmSnVO {
  id: number
  snCode: string
  itemId: number
  itemCode: string
  itemName: string
  specification: string
  batchCode: string
  workOrderId: number
  createTime: string
}

// MES SN 碼生成 VO
export interface WmSnGenerateVO {
  itemId: number
  batchCode?: string
  workOrderId?: number
  snNum: number
}

// MES SN 碼 API
export const WmSnApi = {
  // 生成 SN 碼
  generateSnCodes: async (data: WmSnGenerateVO) => {
    return await request.post({ url: '/mes/wm/sn/generate', data })
  },

  // 查詢 SN 碼分頁
  getSnPage: async (params: any) => {
    return await request.get({ url: '/mes/wm/sn/page', params })
  },

  // 批次刪除 SN 碼
  deleteSnBatch: async (ids: string) => {
    return await request.delete({ url: '/mes/wm/sn/delete-batch', params: { ids } })
  },

  // 匯出 SN 碼 Excel
  exportSnExcel: async (params: any) => {
    return await request.download({ url: '/mes/wm/sn/export-excel', params })
  }
}
