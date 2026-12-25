package cn.iocoder.yudao.module.system.api.dict;

import cn.iocoder.yudao.framework.common.biz.system.dict.DictDataCommonApi;

import java.util.Collection;

/**
 * 字典資料 API 介面
 *
 * @author 芋道原始碼
 */
public interface DictDataApi extends DictDataCommonApi {

    /**
     * 驗證字典資料們是否有效。如下情況，視為無效：
     * 1. 字典資料不存在
     * 2. 字典資料被禁用
     *
     * @param dictType 字典型別
     * @param values   字典資料值的陣列
     */
    void validateDictDataList(String dictType, Collection<String> values);

    /**
     * 驗證字典型別是否存在
     *
     * @param dictType 字典型別
     */
    void validateDictTypeExists(String dictType);

}
