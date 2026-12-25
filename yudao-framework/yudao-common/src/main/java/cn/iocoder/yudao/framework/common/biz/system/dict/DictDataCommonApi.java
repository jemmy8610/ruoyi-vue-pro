package cn.iocoder.yudao.framework.common.biz.system.dict;

import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;

import java.util.List;

/**
 * 字典資料 API 介面
 *
 * @author 芋道原始碼
 */
public interface DictDataCommonApi {

    /**
     * 獲得指定字典型別的字典資料列表
     *
     * @param dictType 字典型別
     * @return 字典資料列表
     */
    List<DictDataRespDTO> getDictDataList(String dictType);

}
