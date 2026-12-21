package cn.iocoder.yudao.module.system.service.dict;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.dict.vo.type.DictTypePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dict.vo.type.DictTypeSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dict.DictTypeDO;

import java.util.List;

/**
 * 字典型別 Service 介面
 *
 * @author 芋道原始碼
 */
public interface DictTypeService {

    /**
     * 建立字典型別
     *
     * @param createReqVO 字典型別資訊
     * @return 字典型別編號
     */
    Long createDictType(DictTypeSaveReqVO createReqVO);

    /**
     * 更新字典型別
     *
     * @param updateReqVO 字典型別資訊
     */
    void updateDictType(DictTypeSaveReqVO updateReqVO);

    /**
     * 刪除字典型別
     *
     * @param id 字典型別編號
     */
    void deleteDictType(Long id);

    /**
     * 批次刪除字典型別
     *
     * @param ids 字典型別編號列表
     */
    void deleteDictTypeList(List<Long> ids);

    /**
     * 獲得字典型別分頁列表
     *
     * @param pageReqVO 分頁請求
     * @return 字典型別分頁列表
     */
    PageResult<DictTypeDO> getDictTypePage(DictTypePageReqVO pageReqVO);

    /**
     * 獲得字典型別詳情
     *
     * @param id 字典型別編號
     * @return 字典型別
     */
    DictTypeDO getDictType(Long id);

    /**
     * 獲得字典型別詳情
     *
     * @param type 字典型別
     * @return 字典型別詳情
     */
    DictTypeDO getDictTypeByType(String type);

    /**
     * 獲得全部字典型別列表
     *
     * @return 字典型別列表
     */
    List<DictTypeDO> getDictTypeList();

}
