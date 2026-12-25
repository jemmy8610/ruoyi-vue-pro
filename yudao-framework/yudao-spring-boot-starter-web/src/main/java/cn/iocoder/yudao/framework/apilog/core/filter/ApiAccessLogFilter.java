package cn.iocoder.yudao.framework.apilog.core.filter;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum;
import cn.iocoder.yudao.framework.common.biz.infra.logger.ApiAccessLogCommonApi;
import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiAccessLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.monitor.TracerUtils;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.web.config.WebProperties;
import cn.iocoder.yudao.framework.web.core.filter.ApiRequestFilter;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Iterator;
import java.util.Map;

import static cn.iocoder.yudao.framework.apilog.core.interceptor.ApiAccessLogInterceptor.ATTRIBUTE_HANDLER_METHOD;
import static cn.iocoder.yudao.framework.common.util.json.JsonUtils.toJsonString;

/**
 * API 存取日誌 Filter
 *
 * 目的：記錄 API 存取日誌到資料庫中
 *
 * @author 芋道原始碼
 */
@Slf4j
public class ApiAccessLogFilter extends ApiRequestFilter {

    /**
     * 預設敏感欄位：存取日誌入庫、非 prod 控制台列印、異常日誌入庫三個出口共用
     */
    private static final String[] SANITIZE_KEYS = new String[]{"password", "token", "accessToken", "refreshToken",
            "refresh_token", // OAuth2 開放介面的重新整理權杖表單引數
            "oldPassword", "newPassword", // 修改密碼
            "secret", "clientSecret", "client_secret", // OAuth2 客戶端、社交客戶端
            "apiKey", "apiSecret", // 簡訊渠道
            "accessKey", "accessSecret", "privateKey", "privateKeyPassphrase"}; // 檔案儲存

    private final String applicationName;

    private final ApiAccessLogCommonApi apiAccessLogApi;

    public ApiAccessLogFilter(WebProperties webProperties, String applicationName, ApiAccessLogCommonApi apiAccessLogApi) {
        super(webProperties);
        this.applicationName = applicationName;
        this.apiAccessLogApi = apiAccessLogApi;
    }

    @Override
    @SuppressWarnings("NullableProblems")
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 獲得開始時間
        LocalDateTime beginTime = LocalDateTime.now();
        // 提前獲得引數，避免 XssFilter 過濾處理
        Map<String, String> queryString = ServletUtils.getParamMap(request);
        String requestBody = ServletUtils.getBody(request);

        try {
            // 繼續過濾器
            filterChain.doFilter(request, response);
            // 正常執行，記錄日誌
            createApiAccessLog(request, beginTime, queryString, requestBody, null);
        } catch (Exception ex) {
            // 異常執行，記錄日誌
            createApiAccessLog(request, beginTime, queryString, requestBody, ex);
            throw ex;
        }
    }

    /**
     * 非同步記錄 API 存取日誌；構建或提交失敗只列印日誌，不影響請求本身
     */
    private void createApiAccessLog(HttpServletRequest request, LocalDateTime beginTime,
                                    Map<String, String> queryString, String requestBody, Exception ex) {
        ApiAccessLogCreateReqDTO accessLog = new ApiAccessLogCreateReqDTO();
        try {
            boolean enable = buildApiAccessLog(accessLog, request, beginTime, queryString, requestBody, ex);
            if (!enable) {
                return;
            }
            apiAccessLogApi.createApiAccessLogAsync(accessLog);
        } catch (Throwable th) {
            log.error("[createApiAccessLog][url({}) log({}) 發生異常]", request.getRequestURI(), toJsonString(accessLog), th);
        }
    }

    /**
     * 填充存取日誌：使用者、訪問結果、請求資訊、耗時和操作資訊
     *
     * 請求引數預設記錄、響應結果預設不記錄，可由 {@link ApiAccessLog} 註解調整。脫敏時移除預設敏感欄位和註解宣告的 sanitizeKeys：
     * 查詢引數只處理第一層 key，請求體遞迴處理整個 JSON，響應結果只遞迴處理 {@link CommonResult} 的 data，code、msg 原樣保留
     *
     * @return 是否需要記錄；{@link ApiAccessLog#enable()} 為 false 時不記錄
     */
    private boolean buildApiAccessLog(ApiAccessLogCreateReqDTO accessLog, HttpServletRequest request, LocalDateTime beginTime,
                                      Map<String, String> queryString, String requestBody, Exception ex) {
        // 判斷：是否要記錄操作日誌
        HandlerMethod handlerMethod = (HandlerMethod) request.getAttribute(ATTRIBUTE_HANDLER_METHOD);
        ApiAccessLog accessLogAnnotation = getApiAccessLogAnnotation(handlerMethod);
        if (accessLogAnnotation != null && BooleanUtil.isFalse(accessLogAnnotation.enable())) {
            return false;
        }

        // 處理使用者資訊
        accessLog.setUserId(WebFrameworkUtils.getLoginUserId(request))
                .setUserType(WebFrameworkUtils.getLoginUserType(request));
        // 設定訪問結果
        CommonResult<?> result = WebFrameworkUtils.getCommonResult(request);
        if (result != null) {
            accessLog.setResultCode(result.getCode()).setResultMsg(result.getMsg());
        } else if (ex != null) {
            accessLog.setResultCode(GlobalErrorCodeConstants.INTERNAL_SERVER_ERROR.getCode())
                    .setResultMsg(ExceptionUtil.getRootCauseMessage(ex));
        } else {
            accessLog.setResultCode(GlobalErrorCodeConstants.SUCCESS.getCode()).setResultMsg("");
        }
        // 設定請求欄位
        accessLog.setTraceId(TracerUtils.getTraceId()).setApplicationName(applicationName)
                .setRequestUrl(request.getRequestURI()).setRequestMethod(request.getMethod())
                .setUserAgent(ServletUtils.getUserAgent(request)).setUserIp(ServletUtils.getClientIP(request));
        String[] sanitizeKeys = accessLogAnnotation != null ? accessLogAnnotation.sanitizeKeys() : null;
        Boolean requestEnable = accessLogAnnotation != null ? accessLogAnnotation.requestEnable() : Boolean.TRUE;
        if (!BooleanUtil.isFalse(requestEnable)) { // 預設記錄，所以判斷 !false
            Map<String, Object> requestParams = MapUtil.<String, Object>builder()
                    .put("query", sanitizeMap(queryString, sanitizeKeys))
                    .put("body", sanitizeJson(requestBody, sanitizeKeys)).build();
            accessLog.setRequestParams(toJsonString(requestParams));
        }
        Boolean responseEnable = accessLogAnnotation != null ? accessLogAnnotation.responseEnable() : Boolean.FALSE;
        if (BooleanUtil.isTrue(responseEnable)) { // 預設不記錄，預設強制要求 true
            accessLog.setResponseBody(sanitizeJson(result, sanitizeKeys));
        }
        // 持續時間
        accessLog.setBeginTime(beginTime).setEndTime(LocalDateTime.now())
                .setDuration((int) LocalDateTimeUtil.between(accessLog.getBeginTime(), accessLog.getEndTime(), ChronoUnit.MILLIS));

        // 操作模組
        if (handlerMethod != null) {
            Tag tagAnnotation = handlerMethod.getBeanType().getAnnotation(Tag.class);
            Operation operationAnnotation = handlerMethod.getMethodAnnotation(Operation.class);
            String operateModule = accessLogAnnotation != null && StrUtil.isNotBlank(accessLogAnnotation.operateModule()) ?
                    accessLogAnnotation.operateModule() :
                    tagAnnotation != null ? StrUtil.nullToDefault(tagAnnotation.name(), tagAnnotation.description()) : null;
            String operateName = accessLogAnnotation != null && StrUtil.isNotBlank(accessLogAnnotation.operateName()) ?
                    accessLogAnnotation.operateName() :
                    operationAnnotation != null ? operationAnnotation.summary() : null;
            OperateTypeEnum operateType = accessLogAnnotation != null && accessLogAnnotation.operateType().length > 0 ?
                    accessLogAnnotation.operateType()[0] : parseOperateLogType(request);
            accessLog.setOperateModule(operateModule).setOperateName(operateName).setOperateType(operateType.getType());
        }
        return true;
    }

    /**
     * 獲得 API 存取日誌註解，方法級配置優先於類級配置
     *
     * @param handlerMethod 處理方法，可為空
     * @return API 存取日誌註解；未配置時返回 null
     */
    public static ApiAccessLog getApiAccessLogAnnotation(HandlerMethod handlerMethod) {
        if (handlerMethod == null) {
            return null;
        }
        ApiAccessLog annotation = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getMethod(), ApiAccessLog.class);
        return annotation != null ? annotation : AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getBeanType(), ApiAccessLog.class);
    }

    // ========== 解析 @ApiAccessLog、@Swagger 註解  ==========

    /**
     * 未在 {@link ApiAccessLog} 指定操作型別時，按 HTTP 方法推斷：GET 查詢、POST 新增、PUT 修改、DELETE 刪除，其它為 OTHER
     */
    private static OperateTypeEnum parseOperateLogType(HttpServletRequest request) {
        RequestMethod requestMethod = RequestMethod.resolve(request.getMethod());
        if (requestMethod == null) {
            return OperateTypeEnum.OTHER;
        }
        switch (requestMethod) {
            case GET:
                return OperateTypeEnum.GET;
            case POST:
                return OperateTypeEnum.CREATE;
            case PUT:
                return OperateTypeEnum.UPDATE;
            case DELETE:
                return OperateTypeEnum.DELETE;
            default:
                return OperateTypeEnum.OTHER;
        }
    }

    // ========== 請求和響應的脫敏邏輯，移除類似 password、token 等敏感欄位 ==========

    /**
     * 脫敏查詢引數，移除預設敏感欄位和註解配置的敏感欄位
     *
     * @param map 查詢引數，會被直接修改
     * @param sanitizeKeys 註解配置的敏感欄位，可為空
     * @return 脫敏後的 JSON 字串；引數為空時返回 null
     */
    public static String sanitizeMap(Map<String, ?> map, String[] sanitizeKeys) {
        if (CollUtil.isEmpty(map)) {
            return null;
        }
        return JsonUtils.toJsonString(sanitizeParamMap(map, sanitizeKeys));
    }

    /**
     * 脫敏查詢引數，移除預設敏感欄位和註解配置的敏感欄位，保留 Map 結構
     *
     * @param map 查詢引數，會被直接修改
     * @param sanitizeKeys 註解配置的敏感欄位，可為空
     * @return 脫敏後的查詢引數，即傳入的 map
     */
    public static Map<String, ?> sanitizeParamMap(Map<String, ?> map, String[] sanitizeKeys) {
        if (CollUtil.isEmpty(map)) {
            return map;
        }
        if (sanitizeKeys != null) {
            MapUtil.removeAny(map, sanitizeKeys);
        }
        MapUtil.removeAny(map, SANITIZE_KEYS);
        return map;
    }

    /**
     * 脫敏 JSON 字串，遞迴移除預設敏感欄位和註解配置的敏感欄位
     *
     * @param jsonString JSON 字串
     * @param sanitizeKeys 註解配置的敏感欄位，可為空
     * @return 脫敏後的 JSON 字串；為空或無法解析時返回 null，不回退原文
     */
    public static String sanitizeJson(String jsonString, String[] sanitizeKeys) {
        if (StrUtil.isEmpty(jsonString)) {
            return null;
        }
        try {
            // 靜默解析：格式錯誤時 parseTree 會列印原文，這裡既不列印也不回退原文
            JsonNode rootNode = JsonUtils.parseObjectQuietly(jsonString, JsonNode.class);
            if (rootNode == null) {
                return null;
            }
            sanitizeJson(rootNode, sanitizeKeys);
            return JsonUtils.toJsonString(rootNode);
        } catch (Exception e) {
            // 脫敏失敗的情況下，直接忽略異常，避免影響使用者請求；原文和解析異常資訊可能包含敏感值，均不記錄
            log.error("[sanitizeJson][脫敏發生異常({})，忽略原文]", e.getClass().getName());
            return null;
        }
    }

    /**
     * 脫敏響應結果，只處理 data 欄位
     *
     * @return 脫敏後的 JSON 字串；結果為空或脫敏失敗時返回 null，不回退原文
     */
    private static String sanitizeJson(CommonResult<?> commonResult, String[] sanitizeKeys) {
        if (commonResult == null) {
            return null;
        }
        try {
            JsonNode rootNode = JsonUtils.parseTree(toJsonString(commonResult));
            sanitizeJson(rootNode.get("data"), sanitizeKeys); // 只處理 data 欄位，不處理 code、msg 欄位，避免錯誤被脫敏掉
            return JsonUtils.toJsonString(rootNode);
        } catch (Exception e) {
            // 脫敏失敗的情況下，直接忽略異常，避免影響使用者請求；原文和解析異常資訊可能包含敏感值，均不記錄
            log.error("[sanitizeJson][脫敏發生異常({})，忽略原文]", e.getClass().getName());
            return null;
        }
    }

    /**
     * 遞迴遍歷 JSON 節點，原地移除預設敏感欄位和 sanitizeKeys 中的欄位
     */
    private static void sanitizeJson(JsonNode node, String[] sanitizeKeys) {
        // 情況零：空節點，例如響應沒有 data 欄位
        if (node == null) {
            return;
        }
        // 情況一：陣列，遍歷處理
        if (node.isArray()) {
            for (JsonNode childNode : node) {
                sanitizeJson(childNode, sanitizeKeys);
            }
            return;
        }
        // 情況二：非 Object，只是某個值，直接返回
        if (!node.isObject()) {
            return;
        }
        //  情況三：Object，遍歷處理
        Iterator<Map.Entry<String, JsonNode>> iterator = node.properties().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, JsonNode> entry = iterator.next();
            if (ArrayUtil.contains(sanitizeKeys, entry.getKey())
                || ArrayUtil.contains(SANITIZE_KEYS, entry.getKey())) {
                iterator.remove();
                continue;
            }
            sanitizeJson(entry.getValue(), sanitizeKeys);
        }
    }

}
