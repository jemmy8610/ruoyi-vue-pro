package cn.iocoder.yudao.module.report.service.goview;

import cn.iocoder.yudao.module.report.controller.admin.goview.vo.data.GoViewDataRespVO;

/**
 * GoView 資料 Service 介面
 *
 * @author 芋道原始碼
 */
public interface GoViewDataService {

    /**
     * 使用 SQL 查詢資料
     *
     * @param sql SQL 語句
     * @return 資料
     */
    GoViewDataRespVO getDataBySQL(String sql);

}
