package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import com.alibaba.fastjson2.JSONObject;
import lombok.experimental.UtilityClass;

import java.util.Map;

/**
 * AJ 文件報表查詢引數的工具類：Word、PDF 預覽時合併庫裡儲存的與請求的查詢引數
 *
 * 查詢引數的解析與驗證各格式仍在自己的處理類裡完成，錯誤碼按格式區分
 *
 * @author 芋道原始碼
 */
@UtilityClass
public class AjDocumentSetParamUtils {

    /**
     * 合併查詢引數：overrides 裡的資料集引數逐個覆蓋 base 裡的；都為空時返回 null（按沒有查詢引數取數，同 Excel）
     *
     * @param base 庫裡儲存的查詢引數，形如 {資料集編碼: {引數名: 值}}，可為空
     * @param overrides 請求的查詢引數，結構同 base，可為空
     * @return 合併後的查詢引數；只有一方時直接返回該方，不復制
     */
    public static JSONObject mergeSetParam(JSONObject base, JSONObject overrides) {
        // 1. 只有一方時直接用它
        if (base == null || overrides == null) {
            return base != null ? base : overrides;
        }
        // 2. 按資料集合並：請求裡的資料集引數逐個覆蓋儲存的，沒出現的引數沿用儲存的
        JSONObject merged = new JSONObject(base);
        for (Map.Entry<String, Object> entry : overrides.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            JSONObject params = new JSONObject();
            if (merged.get(entry.getKey()) instanceof Map) {
                params.putAll(merged.getJSONObject(entry.getKey()));
            }
            params.putAll(overrides.getJSONObject(entry.getKey()));
            merged.put(entry.getKey(), params);
        }
        return merged;
    }

}
