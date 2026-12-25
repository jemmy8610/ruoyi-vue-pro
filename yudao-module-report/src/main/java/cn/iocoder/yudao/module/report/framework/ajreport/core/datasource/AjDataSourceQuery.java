package cn.iocoder.yudao.module.report.framework.ajreport.core.datasource;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SET_PAGE_INVALID;

/**
 * AJ-Report 資料集的取數請求：資料集已完成引數預處理（示例值、前置處理、引數驗證、登入使用者變數），交給 {@link AjDataSourceExecutor} 執行
 *
 * 分頁引數 pageNo、pageSize 在 {@link #params} 裡，由各執行器按自己的規則處理：
 * 關係型先判斷方言是否支援分頁、再解析；MongoDB、Redis 直接解析；HTTP 不解析，只判斷是否帶了分頁引數
 *
 * @author 芋道原始碼
 */
@Data
public class AjDataSourceQuery {

    /**
     * 分頁引數名：頁碼
     */
    public static final String PAGE_NO = "pageNo";
    /**
     * 分頁引數名：每頁條數
     */
    public static final String PAGE_SIZE = "pageSize";

    /**
     * 分頁引數的合法取值：整數，允許 .0 結尾（前端數字轉字串）
     */
    private static final Pattern PAGE_VALUE_PATTERN = Pattern.compile("[0-9]{1,12}(?:\\.0+)?");

    /**
     * 查詢內容，含 ${引數}：關係型為 SQL；HTTP、Elasticsearch SQL 為請求體；MongoDB、Redis 為查詢配置 JSON
     */
    private String query;
    /**
     * 查詢引數：驗證指令碼的替換值已寫入；關係型還含登入使用者變數
     */
    private Map<String, Object> params;
    /**
     * 驗證指令碼執行前的查詢引數：關係型 SQL 片段裡的佔位符使用，其它型別不使用
     */
    private Map<String, Object> rawParams;
    /**
     * SQL 片段引數的引數名：關係型使用，其它型別不使用
     */
    private Set<String> fragmentNames;
    /**
     * 由服務端寫入、不能作為 SQL 片段的引數名（登入使用者變數）：關係型使用，其它型別不使用
     */
    private Set<String> serverParamNames;
    /**
     * 結果集的列名（輸出）：測試預覽時由呼叫方傳入空列表，關係型執行器按資料行查詢的結果集後設資料（getColumnLabel）依次寫入，
     * 查詢 0 行時也有（上游跟進 UP-35）；為 null 時不寫入。其它型別不使用
     */
    private List<String> columns;

    /**
     * 是否帶分頁引數：pageNo、pageSize 同時存在
     */
    public boolean containsPage() {
        return params != null && params.containsKey(PAGE_NO) && params.containsKey(PAGE_SIZE);
    }

    /**
     * 解析分頁引數：沒有分頁引數時為 null；頁碼、條數須是正整數，條數不能超過 max-rows（配置時）
     *
     * @param maxRows 單次查詢的最大行數，yudao.report.ajreport.sql.max-rows；不大於 0 時不限制
     * @return 分頁引數
     */
    // TODO @AI：鏈式呼叫；DONE：專案 lombok.config 開了 lombok.accessors.chain，PageParam 的 setter 可鏈式，同 AiDramaTaskServiceImpl
    // TODO @AI：方法內註解；DONE：已按「判斷是否分頁、解析、驗證上限、構建」補充
    public PageParam buildPageParam(int maxRows) {
        // 1. pageNo、pageSize 沒有同時傳時不分頁，按 max-rows 返回全部
        if (!containsPage()) {
            return null;
        }
        // 2. 解析頁碼、條數：須是正整數
        int pageNo = parsePageValue(params.get(PAGE_NO), PAGE_NO);
        int pageSize = parsePageValue(params.get(PAGE_SIZE), PAGE_SIZE);
        // 3. 條數不能超過 max-rows，避免借分頁繞過單次查詢的行數上限
        if (maxRows > 0 && pageSize > maxRows) {
            throw exception(AJ_DATA_SET_PAGE_INVALID, PAGE_SIZE + " 不能超過 " + maxRows);
        }
        // 4. 構建分頁引數：不經過 PageParam 的 @Max(200) 驗證，上限只以 max-rows 為準
        return new PageParam().setPageNo(pageNo).setPageSize(pageSize);
    }

    /**
     * 分頁引數必須是正整數
     */
    private static int parsePageValue(Object value, String name) {
        String text = value == null ? "" : value.toString().trim();
        // 只認十進位制整數（允許 5.0 這樣值為整數的寫法，JSON 數字可能被解析成 Double）；不認指數、符號、十六進位制
        if (PAGE_VALUE_PATTERN.matcher(text).matches()) {
            BigDecimal number = new BigDecimal(text);
            if (number.signum() > 0 && number.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0) {
                return number.intValueExact();
            }
        }
        throw exception(AJ_DATA_SET_PAGE_INVALID, name + " 必須是正整數");
    }

}
