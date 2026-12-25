package cn.iocoder.yudao.module.report.framework.ajreport.core.script;

import com.alibaba.fastjson2.JSONObject;

import java.util.List;

/**
 * Groovy 資料轉換處理器，替代 AJ-Report 源的 IGroovyHandler
 *
 * @author 芋道原始碼
 */
public interface AjGroovyHandler {

    /**
     * 轉換資料
     *
     * @param data 上一步轉換後的資料行
     * @return 轉換後的資料行
     */
    List<JSONObject> transform(List<JSONObject> data);

}
