package cn.iocoder.yudao.module.system.service.dict;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.dict.vo.data.DictDataPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dict.vo.data.DictDataSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dict.DictDataDO;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * 字典資料 Service 介面
 *
 * @author ruoyi
 */
public interface DictDataService {

    /**
     * 建立字典資料
     *
     * @param createReqVO 字典資料資訊
     * @return 字典資料編號
     */
    Long createDictData(DictDataSaveReqVO createReqVO);

    /**
     * 更新字典資料
     *
     * @param updateReqVO 字典資料資訊
     */
    void updateDictData(DictDataSaveReqVO updateReqVO);

    /**
     * 刪除字典資料
     *
     * @param id 字典資料編號
     */
    void deleteDictData(Long id);

    /**
     * 批次刪除字典資料
     *
     * @param ids 字典資料編號列表
     */
    void deleteDictDataList(List<Long> ids);

    /**
     * 獲得字典資料列表
     *
     * @param status   狀態
     * @param dictType 字典型別
     * @return 字典資料全列表
     */
    List<DictDataDO> getDictDataList(@Nullable Integer status, @Nullable String dictType);

    /**
     * 獲得字典資料分頁列表
     *
     * @param pageReqVO 分頁請求
     * @return 字典資料分頁列表
     */
    PageResult<DictDataDO> getDictDataPage(DictDataPageReqVO pageReqVO);

    /**
     * 獲得字典資料詳情
     *
     * @param id 字典資料編號
     * @return 字典資料
     */
    DictDataDO getDictData(Long id);

    /**
     * 獲得指定字典型別的資料數量
     *
     * @param dictType 字典型別
     * @return 資料數量
     */
    long getDictDataCountByDictType(String dictType);

    /**
     * 校驗字典資料們是否有效。如下情況，視為無效：
     * 1. 字典資料不存在
     * 2. 字典資料被禁用
     *
     * @param dictType 字典型別
     * @param values   字典資料值的陣列
     */
    void validateDictDataList(String dictType, Collection<String> values);

    /**
     * 獲得指定的字典資料
     *
     * @param dictType 字典型別
     * @param value    字典資料值
     * @return 字典資料
     */
    DictDataDO getDictDataByDictTypeAndValue(String dictType, String value);

    /**
     * 解析獲得指定的字典資料，從快取中
     *
     * @param dictType 字典型別
     * @param label    字典資料標籤
     * @return 字典資料
     */
    DictDataDO parseDictData(String dictType, String label);

    /**
     * 獲得指定資料型別的字典資料列表
     *
     * @param dictType 字典型別
     * @return 字典資料列表
     */
    List<DictDataDO> getDictDataListByDictType(String dictType);

}
