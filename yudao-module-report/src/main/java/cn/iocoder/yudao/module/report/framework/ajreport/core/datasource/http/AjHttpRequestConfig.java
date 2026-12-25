package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http;

import com.alibaba.fastjson2.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;

import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_API_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_BODY;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_HEADER;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_METHOD;

/**
 * AJ-Report HTTP 請求配置：請求地址、請求方式、請求頭、請求體，交給 {@link AjHttpExecutor} 發請求
 *
 * 兩個來源的鍵名相同：HTTP 資料集的請求資訊（資料集的 query），HTTP 類資料來源的連線配置（AjDataSourceDO.config）。
 * JSON 原文由呼叫方在解析邊界用 fastjson 寬鬆解析（同源），再由 {@link #of(JSONObject)} 轉成本類；
 * 只在記憶體裡使用，{@link #toString()} 不輸出地址、請求頭、請求體（可能帶權杖）
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
public class AjHttpRequestConfig {

    /**
     * 請求地址，可含 ${引數}
     */
    private String apiUrl;
    /**
     * 請求方式
     */
    private String method;
    /**
     * 請求頭 JSON 文字，可含 ${引數}：先替換引數，再解析
     */
    private String header;
    /**
     * 請求體，可含 ${引數}；HTTP 類資料來源取數時不用它，請求體是資料集的 query
     */
    private String body;

    /**
     * 由已解析的 JSON 物件轉換：取值同源 {@link JSONObject#getString(String)}，
     * 請求頭、請求體寫成 JSON 物件時得到其 JSON 文字，寫成字串時原樣
     *
     * @param config 請求配置 JSON 物件
     * @return 請求配置
     */
    public static AjHttpRequestConfig of(JSONObject config) {
        return new AjHttpRequestConfig(config.getString(CONFIG_KEY_API_URL), config.getString(CONFIG_KEY_METHOD),
                config.getString(CONFIG_KEY_HEADER), config.getString(CONFIG_KEY_BODY));
    }

    @Override
    public String toString() { // 不輸出地址、請求頭、請求體
        return "AjHttpRequestConfig(method=" + method + ")";
    }

}
