package cn.iocoder.yudao.module.infra.service.codegen;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.CodegenCreateListReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.CodegenUpdateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.CodegenTablePageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.DatabaseTableRespVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;

import java.util.List;
import java.util.Map;

/**
 * 程式碼產生 Service 介面
 *
 * @author 芋道原始碼
 */
public interface CodegenService {

    /**
     * 基於資料庫的表結構，建立程式碼產生器的表定義
     *
     * @param author 作者
     * @param reqVO  表資訊
     * @return 建立的表定義的編號陣列
     */
    List<Long> createCodegenList(String author, CodegenCreateListReqVO reqVO);

    /**
     * 更新資料庫的表和欄位定義
     *
     * @param updateReqVO 更新資訊
     */
    void updateCodegen(CodegenUpdateReqVO updateReqVO);

    /**
     * 基於資料庫的表結構，同步資料庫的表和欄位定義
     *
     * @param tableId 表編號
     */
    void syncCodegenFromDB(Long tableId);

    /**
     * 刪除資料庫的表和欄位定義
     *
     * @param tableId 資料編號
     */
    void deleteCodegen(Long tableId);

    /**
     * 批次刪除資料庫的表和欄位定義
     *
     * @param tableIds 資料編號列表
     */
    void deleteCodegenList(List<Long> tableIds);

    /**
     * 獲得表定義列表
     *
     * @param dataSourceConfigId 資料來源設定的編號
     * @return 表定義列表
     */
    List<CodegenTableDO> getCodegenTableList(Long dataSourceConfigId);

    /**
     * 獲得表定義分頁
     *
     * @param pageReqVO 分頁條件
     * @return 表定義分頁
     */
    PageResult<CodegenTableDO> getCodegenTablePage(CodegenTablePageReqVO pageReqVO);

    /**
     * 獲得表定義
     *
     * @param id 表編號
     * @return 表定義
     */
    CodegenTableDO getCodegenTable(Long id);

    /**
     * 獲得指定表的欄位定義陣列
     *
     * @param tableId 表編號
     * @return 欄位定義陣列
     */
    List<CodegenColumnDO> getCodegenColumnListByTableId(Long tableId);

    /**
     * 執行指定表的程式碼產生
     *
     * @param tableId 表編號
     * @return 生成結果。key 為檔案路徑，value 為對應的程式碼內容
     */
    Map<String, String> generateCodes(Long tableId);

    /**
     * 獲得資料庫自帶的表定義列表
     *
     * @param dataSourceConfigId 資料來源的配置編號
     * @param name               表名稱
     * @param comment            表描述
     * @return 表定義列表
     */
    List<DatabaseTableRespVO> getDatabaseTableList(Long dataSourceConfigId, String name, String comment);

}
