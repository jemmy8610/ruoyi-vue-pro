package cn.iocoder.yudao.module.report.service.ureport2;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FilePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * UReport2 報表範本 Service 介面
 *
 * 範本按目前租戶隔離，租戶由資料庫多租戶外掛自動處理
 *
 * @author 芋道原始碼
 */
public interface UReport2FileService {

    /**
     * 儲存範本：不存在時建立，存在時更新內容；儲存後，釋出範本的新版本號
     *
     * @param saveReqVO 儲存資訊
     * @return 本次儲存釋出的版本號
     */
    String saveFile(@Valid UReport2FileSaveReqVO saveReqVO);

    /**
     * 刪除範本；刪除後，釋出範本的新版本號
     *
     * @param name 範本名稱，不包含儲存字首
     */
    void deleteFileByName(String name);

    /**
     * 刪除範本；刪除後，釋出範本的新版本號
     *
     * @param id 編號
     */
    void deleteFile(Long id);

    /**
     * 獲得範本
     *
     * @param name 範本名稱，不包含儲存字首
     * @return 範本
     */
    UReport2FileDO getFileByName(String name);

    /**
     * 獲得範本列表，不包含範本內容
     *
     * @return 範本列表
     */
    List<UReport2FileDO> getFileList();

    /**
     * 獲得範本分頁，不包含範本內容
     *
     * @param pageReqVO 分頁查詢
     * @return 範本分頁
     */
    PageResult<UReport2FileDO> getFilePage(UReport2FilePageReqVO pageReqVO);

}
