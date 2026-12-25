import request from '@/config/axios'

// MES 產品收貨單行 VO
export interface WmProductRecptLineVO {
  id: number
  recptId: number
  itemId: number
  itemCode: string
  itemName: string
  specification: string
  unitMeasureName: string
  receivedQuantity: number
  batchId: number
  batchCode: string
  remark: string
  createTime: string
}

// MES 產品收貨單行 API
export const WmProductRecptLineApi = {
  // 查詢產品收貨單行分頁
  getProductRecptLinePage: async (params: any) => {
    return await request.get({ url: '/mes/wm/product-recpt-line/page', params })
  },

  // 查詢產品收貨單行詳情
  getProductRecptLine: async (id: number) => {
    return await request.get({ url: '/mes/wm/product-recpt-line/get?id=' + id })
  },

  // 新增產品收貨單行
  createProductRecptLine: async (data: WmProductRecptLineVO) => {
    return await request.post({ url: '/mes/wm/product-recpt-line/create', data })
  },

  // 修改產品收貨單行
  updateProductRecptLine: async (data: WmProductRecptLineVO) => {
    return await request.put({ url: '/mes/wm/product-recpt-line/update', data })
  },

  // 刪除產品收貨單行
  deleteProductRecptLine: async (id: number) => {
    return await request.delete({ url: '/mes/wm/product-recpt-line/delete?id=' + id })
  }
}
