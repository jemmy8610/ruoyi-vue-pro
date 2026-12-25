import request from '@/config/axios'

// MES 產品收貨單 VO
export interface WmProductRecptVO {
  id: number
  code: string
  name: string
  workOrderId: number
  workOrderCode: string
  itemId: number
  itemCode: string
  itemName: string
  specification: string
  unitMeasureName: string
  receiptDate: string
  status: number
  remark: string
  createTime: string
}

// MES 產品收貨單 API
export const WmProductRecptApi = {
  // 查詢產品收貨單分頁
  getProductRecptPage: async (params: any) => {
    return await request.get({ url: '/mes/wm/product-recpt/page', params })
  },

  // 查詢產品收貨單詳情
  getProductRecpt: async (id: number) => {
    return await request.get({ url: '/mes/wm/product-recpt/get?id=' + id })
  },

  // 新增產品收貨單
  createProductRecpt: async (data: WmProductRecptVO) => {
    return await request.post({ url: '/mes/wm/product-recpt/create', data })
  },

  // 修改產品收貨單
  updateProductRecpt: async (data: WmProductRecptVO) => {
    return await request.put({ url: '/mes/wm/product-recpt/update', data })
  },

  // 刪除產品收貨單
  deleteProductRecpt: async (id: number) => {
    return await request.delete({ url: '/mes/wm/product-recpt/delete?id=' + id })
  },

  // 提交產品收貨單
  submitProductRecpt: async (id: number) => {
    return await request.put({ url: '/mes/wm/product-recpt/submit?id=' + id })
  },

  // 執行上架
  stockProductRecpt: async (id: number) => {
    return await request.put({ url: '/mes/wm/product-recpt/stock?id=' + id })
  },

  // 執行入庫
  executeProductRecpt: async (id: number) => {
    return await request.put({ url: '/mes/wm/product-recpt/execute?id=' + id })
  },

  // 取消產品收貨單
  cancelProductRecpt: async (id: number) => {
    return await request.put({ url: '/mes/wm/product-recpt/cancel?id=' + id })
  },

  // 匯出產品收貨單 Excel
  exportProductRecpt: async (params: any) => {
    return await request.download({ url: '/mes/wm/product-recpt/export-excel', params })
  }
}
