import request from '@/config/axios'

// MES 產品收貨單明細 VO
export interface WmProductRecptDetailVO {
  id: number
  lineId: number
  recptId: number
  itemId: number
  itemCode: string
  itemName: string
  specification: string
  unitMeasureName: string
  quantity: number
  batchId: number
  warehouseId: number
  warehouseName: string
  locationId: number
  locationName: string
  areaId: number
  areaName: string
  remark: string
  createTime: string
}

// MES 產品收貨單明細 API
export const WmProductRecptDetailApi = {
  // 查詢產品收貨單明細詳情
  getProductRecptDetail: async (id: number) => {
    return await request.get({ url: '/mes/wm/product-recpt-detail/get?id=' + id })
  },

  // 查詢產品收貨單明細列表（按行編號）
  getProductRecptDetailListByLineId: async (lineId: number) => {
    return await request.get({ url: '/mes/wm/product-recpt-detail/list-by-line?lineId=' + lineId })
  },

  // 新增產品收貨單明細
  createProductRecptDetail: async (data: WmProductRecptDetailVO) => {
    return await request.post({ url: '/mes/wm/product-recpt-detail/create', data })
  },

  // 修改產品收貨單明細
  updateProductRecptDetail: async (data: WmProductRecptDetailVO) => {
    return await request.put({ url: '/mes/wm/product-recpt-detail/update', data })
  },

  // 刪除產品收貨單明細
  deleteProductRecptDetail: async (id: number) => {
    return await request.delete({ url: '/mes/wm/product-recpt-detail/delete?id=' + id })
  }
}
