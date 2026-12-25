package cn.iocoder.yudao.framework.web.core.handler;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.apilog.core.filter.ApiAccessLogFilter;
import cn.iocoder.yudao.framework.apilog.core.interceptor.ApiAccessLogInterceptor;
import cn.iocoder.yudao.framework.common.biz.infra.logger.ApiErrorLogCommonApi;
import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiErrorLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.collection.SetUtils;
import cn.iocoder.yudao.framework.common.util.jdbc.JdbcExceptionUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.monitor.TracerUtils;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import com.google.common.util.concurrent.UncheckedExecutionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.Assert;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.*;

/**
 * 全域性異常處理器，將 Exception 翻譯成 CommonResult + 對應的異常編號
 *
 * @author 芋道原始碼
 */
@RestControllerAdvice
@Order(0) // 優先於三方庫預設的全域性異常處理器，例如 JimuReport
@AllArgsConstructor
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 忽略的 ServiceException 錯誤提示，避免列印過多 logger
     */
    public static final Set<String> IGNORE_ERROR_MESSAGES = SetUtils.asSet("無效的重新整理權杖");

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    private final String applicationName;

    private final ApiErrorLogCommonApi apiErrorLogApi;

    /**
     * 處理所有異常，主要是提供給 Filter 使用
     * 因為 Filter 不走 SpringMVC 的流程，但是我們又需要兜底處理異常，所以這裡提供一個全量的異常處理過程，保持邏輯統一。
     *
     * @param request 請求
     * @param ex 異常
     * @return 通用返回
     */
    public CommonResult<?> allExceptionHandler(HttpServletRequest request, Throwable ex) {
        if (ex instanceof MissingServletRequestParameterException) {
            return missingServletRequestParameterExceptionHandler((MissingServletRequestParameterException) ex);
        }
        if (ex instanceof MethodArgumentTypeMismatchException) {
            return methodArgumentTypeMismatchExceptionHandler((MethodArgumentTypeMismatchException) ex);
        }
        if (ex instanceof MethodArgumentNotValidException) {
            return methodArgumentNotValidExceptionExceptionHandler((MethodArgumentNotValidException) ex);
        }
        if (ex instanceof BindException) {
            return bindExceptionHandler((BindException) ex);
        }
        if (ex instanceof ConstraintViolationException) {
            return constraintViolationExceptionHandler((ConstraintViolationException) ex);
        }
        if (ex instanceof ValidationException) {
            return validationException((ValidationException) ex);
        }
        if (ex instanceof MaxUploadSizeExceededException) {
            return maxUploadSizeExceededExceptionHandler((MaxUploadSizeExceededException) ex);
        }
        if (ex instanceof NoHandlerFoundException) {
            return noHandlerFoundExceptionHandler((NoHandlerFoundException) ex);
        }
        if (ex instanceof NoResourceFoundException) {
            return noResourceFoundExceptionHandler(request, (NoResourceFoundException) ex);
        }
        if (ex instanceof HttpRequestMethodNotSupportedException) {
            return httpRequestMethodNotSupportedExceptionHandler((HttpRequestMethodNotSupportedException) ex);
        }
        if (ex instanceof HttpMediaTypeNotSupportedException) {
            return httpMediaTypeNotSupportedExceptionHandler((HttpMediaTypeNotSupportedException) ex);
        }
        if (ex instanceof ServiceException) {
            return serviceExceptionHandler((ServiceException) ex);
        }
        if (ex instanceof AccessDeniedException) {
            return accessDeniedExceptionHandler(request, (AccessDeniedException) ex);
        }
        return defaultExceptionHandler(request, ex);
    }

    /**
     * 處理 SpringMVC 請求引數缺失
     *
     * 例如說，介面上設定了 @RequestParam("xx") 引數，結果並未傳遞 xx 引數
     */
    @ExceptionHandler(value = MissingServletRequestParameterException.class)
    public CommonResult<?> missingServletRequestParameterExceptionHandler(MissingServletRequestParameterException ex) {
        log.warn("[missingServletRequestParameterExceptionHandler]", ex);
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數缺失:%s", ex.getParameterName()));
    }

    /**
     * 處理 SpringMVC 請求引數型別錯誤
     *
     * 例如說，介面上設定了 @RequestParam("xx") 引數為 Integer，結果傳遞 xx 引數型別為 String
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public CommonResult<?> methodArgumentTypeMismatchExceptionHandler(MethodArgumentTypeMismatchException ex) {
        log.warn("[methodArgumentTypeMismatchExceptionHandler]", ex);
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數型別錯誤:%s", ex.getMessage()));
    }

    /**
     * 處理 SpringMVC 引數驗證不正確
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public CommonResult<?> methodArgumentNotValidExceptionExceptionHandler(MethodArgumentNotValidException ex) {
        log.warn("[methodArgumentNotValidExceptionExceptionHandler]", ex);
        // 取得 errorMessage
        String errorMessage = null;
        FieldError fieldError = ex.getBindingResult().getFieldError();
        if (fieldError == null) {
            // 組合驗證，參考自 https://t.zsxq.com/3HVTx
            List<ObjectError> allErrors = ex.getBindingResult().getAllErrors();
            if (CollUtil.isNotEmpty(allErrors)) {
                errorMessage = allErrors.get(0).getDefaultMessage();
            }
        } else {
            errorMessage = fieldError.getDefaultMessage();
        }
        // 轉換 CommonResult
        if (StrUtil.isEmpty(errorMessage)) {
            return CommonResult.error(BAD_REQUEST);
        }
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數不正確:%s", errorMessage));
    }

    /**
     * 處理 SpringMVC 引數繫結不正確，本質上也是透過 Validator 驗證
     */
    @ExceptionHandler(BindException.class)
    public CommonResult<?> bindExceptionHandler(BindException ex) {
        log.warn("[handleBindException]", ex);
        FieldError fieldError = ex.getFieldError();
        assert fieldError != null; // 斷言，避免告警
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數不正確:%s", fieldError.getDefaultMessage()));
    }

    /**
     * 處理 SpringMVC 請求引數型別錯誤
     *
     * 例如說，介面上設定了 @RequestBody 實體中 xx 屬性型別為 Integer，結果傳遞 xx 引數型別為 String
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @SuppressWarnings("PatternVariableCanBeUsed")
    public CommonResult<?> methodArgumentTypeInvalidFormatExceptionHandler(HttpMessageNotReadableException ex) {
        log.warn("[methodArgumentTypeInvalidFormatExceptionHandler]", ex);
        if (ex.getCause() instanceof InvalidFormatException) {
            InvalidFormatException invalidFormatException = (InvalidFormatException) ex.getCause();
            return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數型別錯誤:%s", invalidFormatException.getValue()));
        }
        // JSON 結構與引數型別不匹配，例如說 Map 欄位傳了陣列，屬於客戶端引數錯誤
        if (ex.getCause() instanceof MismatchedInputException) {
            String path = getJsonPath((MismatchedInputException) ex.getCause());
            return CommonResult.error(BAD_REQUEST.getCode(), StrUtil.isEmpty(path) ? "請求引數型別錯誤"
                    : String.format("請求引數型別錯誤:%s", path));
        }
        if (StrUtil.startWith(ex.getMessage(), "Required request body is missing")) {
            return CommonResult.error(BAD_REQUEST.getCode(), "請求引數型別錯誤: request body 缺失");
        }
        return defaultExceptionHandler(ServletUtils.getRequest(), ex);
    }

    /**
     * 獲得 JSON 異常的欄位路徑，例如說 reasoningConfig.levels[0].options
     */
    private static String getJsonPath(JacksonException ex) {
        String path = CollUtil.join(ex.getPath(), "", reference -> reference.getPropertyName() != null
                ? StrUtil.DOT + reference.getPropertyName()
                : reference.getIndex() >= 0 ? "[" + reference.getIndex() + "]" : "");
        return StrUtil.removePrefix(path, StrUtil.DOT);
    }

    /**
     * 處理 Validator 驗證不透過產生的異常
     */
    @ExceptionHandler(value = ConstraintViolationException.class)
    public CommonResult<?> constraintViolationExceptionHandler(ConstraintViolationException ex) {
        log.warn("[constraintViolationExceptionHandler]", ex);
        ConstraintViolation<?> constraintViolation = ex.getConstraintViolations().iterator().next();
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求引數不正確:%s", constraintViolation.getMessage()));
    }

    /**
     * 處理 Dubbo Consumer 本地引數驗證時，丟擲的 ValidationException 異常
     */
    @ExceptionHandler(value = ValidationException.class)
    public CommonResult<?> validationException(ValidationException ex) {
        log.warn("[constraintViolationExceptionHandler]", ex);
        // 無法拼接明細的錯誤資訊，因為 Dubbo Consumer 丟擲 ValidationException 異常時，是直接的字串資訊，且人類不可讀
        return CommonResult.error(BAD_REQUEST);
    }

    /**
     * 處理上傳檔案過大異常
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public CommonResult<?> maxUploadSizeExceededExceptionHandler(MaxUploadSizeExceededException ex) {
        return CommonResult.error(BAD_REQUEST.getCode(), "上傳檔案過大，請調整後重試");
    }

    /**
     * 處理 SpringMVC 請求地址不存在
     *
     * 注意，它需要設定如下兩個設定項：
     * 1. spring.mvc.throw-exception-if-no-handler-found 為 true
     * 2. spring.mvc.static-path-pattern 為 /statics/**
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public CommonResult<?> noHandlerFoundExceptionHandler(NoHandlerFoundException ex) {
        log.warn("[noHandlerFoundExceptionHandler]", ex);
        return CommonResult.error(NOT_FOUND.getCode(), String.format("請求地址不存在:%s", ex.getRequestURL()));
    }

    /**
     * 處理 SpringMVC 請求地址不存在
     */
    @ExceptionHandler(NoResourceFoundException.class)
    private CommonResult<?> noResourceFoundExceptionHandler(HttpServletRequest req, NoResourceFoundException ex) {
        log.warn("[noResourceFoundExceptionHandler]", ex);
        return CommonResult.error(NOT_FOUND.getCode(), String.format("請求地址不存在:%s", ex.getResourcePath()));
    }

    /**
     * 處理 SpringMVC 請求方法不正確
     *
     * 例如說，A 介面的方法為 GET 方式，結果請求方法為 POST 方式，導致不匹配
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public CommonResult<?> httpRequestMethodNotSupportedExceptionHandler(HttpRequestMethodNotSupportedException ex) {
        log.warn("[httpRequestMethodNotSupportedExceptionHandler]", ex);
        return CommonResult.error(METHOD_NOT_ALLOWED.getCode(), String.format("請求方法不正確:%s", ex.getMessage()));
    }

    /**
     * 處理 SpringMVC 請求的 Content-Type 不正確
     *
     * 例如說，A 介面的 Content-Type 為 application/json，結果請求的 Content-Type 為 application/octet-stream，導致不匹配
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public CommonResult<?> httpMediaTypeNotSupportedExceptionHandler(HttpMediaTypeNotSupportedException ex) {
        log.warn("[httpMediaTypeNotSupportedExceptionHandler]", ex);
        return CommonResult.error(BAD_REQUEST.getCode(), String.format("請求型別不正確:%s", ex.getMessage()));
    }

    /**
     * 處理 Spring Security 許可權不足的異常
     *
     * 來源是，使用 @PreAuthorize 註解，AOP 進行許可權攔截
     */
    @ExceptionHandler(value = AccessDeniedException.class)
    public CommonResult<?> accessDeniedExceptionHandler(HttpServletRequest req, AccessDeniedException ex) {
        log.warn("[accessDeniedExceptionHandler][userId({}) 無法訪問 url({})]", WebFrameworkUtils.getLoginUserId(req),
                req.getRequestURL(), ex);
        return CommonResult.error(FORBIDDEN);
    }

    /**
     * 處理 Guava UncheckedExecutionException
     *
     * 例如說，快取載入報錯，可見 <a href="https://t.zsxq.com/UszdH">https://t.zsxq.com/UszdH</a>
     */
    @ExceptionHandler(value = UncheckedExecutionException.class)
    public CommonResult<?> uncheckedExecutionExceptionHandler(HttpServletRequest req, UncheckedExecutionException ex) {
        return allExceptionHandler(req, ex.getCause());
    }

    /**
     * 處理業務異常 ServiceException
     *
     * 例如說，商品庫存不足，使用者手機號碼已存在。
     */
    @ExceptionHandler(value = ServiceException.class)
    public CommonResult<?> serviceExceptionHandler(ServiceException ex) {
        // 不包含的時候，才進行列印，避免 ex 堆疊過多
        if (!IGNORE_ERROR_MESSAGES.contains(ex.getMessage())) {
            // 即使列印，也只列印第一層 StackTraceElement，並且使用 warn 在控制台輸出，更容易看到
            try {
                StackTraceElement[] stackTraces = ex.getStackTrace();
                for (StackTraceElement stackTrace : stackTraces) {
                    if (ObjUtil.notEqual(stackTrace.getClassName(), ServiceExceptionUtil.class.getName())) {
                        log.warn("[serviceExceptionHandler]\n\t{}", stackTrace);
                        break;
                    }
                }
            } catch (Exception ignored) {
                // 忽略日誌，避免影響主流程
            }
        }
        // ServiceException 的錯誤碼可能為成功碼，直接呼叫 CommonResult.error 會丟擲異常，此處統一按系統異常處理。
        // 詳見 Issue #1196：https://github.com/YunaiV/ruoyi-vue-pro/issues/1196
        if (CommonResult.isSuccess(ex.getCode())) {
            return CommonResult.error(INTERNAL_SERVER_ERROR.getCode(), INTERNAL_SERVER_ERROR.getMsg());
        }
        return CommonResult.error(ex.getCode(), ex.getMessage());
    }

    /**
     * 處理系統異常，兜底處理所有的一切
     */
    @ExceptionHandler(value = Exception.class)
    public CommonResult<?> defaultExceptionHandler(HttpServletRequest req, Throwable ex) {
        // 特殊：如果是 ServiceException 的異常，則直接返回
        // 例如說：https://gitee.com/zhijiantianya/yudao-cloud/issues/ICSSRM、https://gitee.com/zhijiantianya/yudao-cloud/issues/ICT6FM
        if (ex.getCause() != null && ex.getCause() instanceof ServiceException) {
            return serviceExceptionHandler((ServiceException) ex.getCause());
        }

        // 情況一：處理表不存在的異常
        CommonResult<?> tableNotExistsResult = handleTableNotExists(ex);
        if (tableNotExistsResult != null) {
            return tableNotExistsResult;
        }

        // 情況二：處理異常
        log.error("[defaultExceptionHandler]", ex);
        // 插入異常日誌
        createExceptionLog(req, ex);
        // 返回 ERROR CommonResult
        return CommonResult.error(INTERNAL_SERVER_ERROR.getCode(), INTERNAL_SERVER_ERROR.getMsg());
    }

    /**
     * 非同步記錄 API 錯誤日誌；構建或提交失敗只列印日誌，不影響異常響應的返回
     */
    private void createExceptionLog(HttpServletRequest req, Throwable e) {
        // 插入錯誤日誌
        ApiErrorLogCreateReqDTO errorLog = new ApiErrorLogCreateReqDTO();
        try {
            // 初始化 errorLog
            buildExceptionLog(errorLog, req, e);
            // 執行插入 errorLog
            apiErrorLogApi.createApiErrorLogAsync(errorLog);
        } catch (Throwable th) {
            log.error("[createExceptionLog][url({}) log({}) 發生異常]", req.getRequestURI(),  JsonUtils.toJsonString(errorLog), th);
        }
    }

    /**
     * 填充錯誤日誌：登入使用者、異常資訊與丟擲位置、請求資訊；請求引數按存取日誌的規則脫敏
     *
     * @param errorLog 待填充的錯誤日誌
     * @param request 請求
     * @param e 異常，堆疊不能為空
     */
    private void buildExceptionLog(ApiErrorLogCreateReqDTO errorLog, HttpServletRequest request, Throwable e) {
        // 處理使用者資訊
        errorLog.setUserId(WebFrameworkUtils.getLoginUserId(request))
                .setUserType(WebFrameworkUtils.getLoginUserType(request));
        // 設定異常欄位
        errorLog.setExceptionName(e.getClass().getName())
                .setExceptionMessage(ExceptionUtil.getMessage(e))
                .setExceptionRootCauseMessage(ExceptionUtil.getRootCauseMessage(e))
                .setExceptionStackTrace(ExceptionUtil.stacktraceToString(e));
        StackTraceElement[] stackTraceElements = e.getStackTrace();
        Assert.notEmpty(stackTraceElements, "異常 stackTraceElements 不能為空");
        StackTraceElement stackTraceElement = stackTraceElements[0];
        errorLog.setExceptionClassName(stackTraceElement.getClassName())
                .setExceptionFileName(stackTraceElement.getFileName())
                .setExceptionMethodName(stackTraceElement.getMethodName())
                .setExceptionLineNumber(stackTraceElement.getLineNumber());
        // 設定其它欄位
        errorLog.setTraceId(TracerUtils.getTraceId())
                .setApplicationName(applicationName)
                .setRequestUrl(request.getRequestURI());
        // 請求引數與存取日誌使用相同的脫敏規則，異常堆疊不受影響
        ApiAccessLog accessLogAnnotation = ApiAccessLogFilter.getApiAccessLogAnnotation(
                (HandlerMethod) request.getAttribute(ApiAccessLogInterceptor.ATTRIBUTE_HANDLER_METHOD));
        String[] sanitizeKeys = accessLogAnnotation != null ? accessLogAnnotation.sanitizeKeys() : null;
        Map<String, Object> requestParams = MapUtil.<String, Object>builder()
                .put("query", ApiAccessLogFilter.sanitizeParamMap(ServletUtils.getParamMap(request), sanitizeKeys))
                .put("body", ApiAccessLogFilter.sanitizeJson(ServletUtils.getBody(request), sanitizeKeys)).build();
        errorLog.setRequestParams(JsonUtils.toJsonString(requestParams))
                .setRequestMethod(request.getMethod())
                .setUserAgent(ServletUtils.getUserAgent(request))
                .setUserIp(ServletUtils.getClientIP(request))
                .setExceptionTime(LocalDateTime.now());
    }

    /**
     * 處理 Table 不存在的異常情況
     *
     * @param ex 異常
     * @return 如果是 Table 不存在的異常，則返回對應的 CommonResult
     */
    private CommonResult<?> handleTableNotExists(Throwable ex) {
        if (!JdbcExceptionUtils.isTableNotExists(ex)) {
            return null;
        }
        String message = StrUtil.nullToEmpty(ExceptionUtil.getRootCauseMessage(ex));
        // 1. 工作流
        if (message.contains("bpm_")) {
            log.error("[工作流模組 yudao-module-bpm - 表結構未匯入][參考 https://cloud.iocoder.cn/bpm/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[工作流模組 yudao-module-bpm - 表結構未匯入][參考 https://cloud.iocoder.cn/bpm/ 開啟]");
        }
        // 2. 支付平台
        if (message.contains("pay_")) {
            log.error("[支付模組 yudao-module-pay - 表結構未匯入][參考 https://cloud.iocoder.cn/pay/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[支付模組 yudao-module-pay - 表結構未匯入][參考 https://cloud.iocoder.cn/pay/build/ 開啟]");
        }
        // 3. 資料報表
        if (message.contains("report_")) {
            log.error("[報表模組 yudao-module-report - 表結構未匯入][參考 https://cloud.iocoder.cn/report/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[報表模組 yudao-module-report - 表結構未匯入][參考 https://cloud.iocoder.cn/report/ 開啟]");
        }
        // 4. 微信公眾號
        if (message.contains("mp_")) {
            log.error("[微信公眾號 yudao-module-mp - 表結構未匯入][參考 https://cloud.iocoder.cn/mp/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[微信公眾號 yudao-module-mp - 表結構未匯入][參考 https://cloud.iocoder.cn/mp/build/ 開啟]");
        }
        // 5. 商城系統
        if (StrUtil.containsAny(message, "product_", "promotion_", "trade_")) {
            log.error("[商城系統 yudao-module-mall - 表結構未匯入][參考 https://cloud.iocoder.cn/mall/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[商城系統 yudao-module-mall - 表結構未匯入][參考 https://cloud.iocoder.cn/mall/build/ 開啟]");
        }
        // 6. ERP 系統
        if (message.contains("erp_")) {
            log.error("[ERP 系統 yudao-module-erp - 表結構未匯入][參考 https://cloud.iocoder.cn/erp/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[ERP 系統 yudao-module-erp - 表結構未匯入][參考 https://cloud.iocoder.cn/erp/build/ 開啟]");
        }
        // 7. WMS 倉庫管理系統
        if (message.contains("wms_")) {
            log.error("[WMS 倉庫管理系統 yudao-module-wms - 表結構未匯入][參考 https://doc.iocoder.cn/wms/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[WMS 倉庫管理系統 yudao-module-wms - 表結構未匯入][參考 https://doc.iocoder.cn/wms/build/ 開啟]");
        }
        // 8. CRM 系統
        if (message.contains("crm_")) {
            log.error("[CRM 系統 yudao-module-crm - 表結構未匯入][參考 https://cloud.iocoder.cn/crm/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[CRM 系統 yudao-module-crm - 表結構未匯入][參考 https://cloud.iocoder.cn/crm/build/ 開啟]");
        }
        // 9. MES 系統
        if (message.contains("mes_")) {
            log.error("[MES 系統 yudao-module-mes - 表結構未匯入][參考 https://doc.iocoder.cn/mes/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[MES 系統 yudao-module-mes - 表結構未匯入][參考 https://doc.iocoder.cn/mes/build/ 開啟]");
        }
        // 10. HRM 人力資源管理系統
        if (message.contains("hrm_")) {
            log.error("[HRM 人力資源管理系統 yudao-module-hrm - 表結構未匯入][參考 https://doc.iocoder.cn/hrm/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[HRM 人力資源管理系統 yudao-module-hrm - 表結構未匯入][參考 https://doc.iocoder.cn/hrm/build/ 開啟]");
        }
        // 11. FMS 財務管理系統
        if (message.contains("fms_")) {
            log.error("[FMS 財務管理系統 yudao-module-fms - 表結構未匯入][參考 https://doc.iocoder.cn/fms/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[FMS 財務管理系統 yudao-module-fms - 表結構未匯入][參考 https://doc.iocoder.cn/fms/build/ 開啟]");
        }
        // 12. PMS 專案管理系統
        if (message.contains("pms_")) {
            log.error("[PMS 專案管理系統 yudao-module-pms - 表結構未匯入][參考 https://doc.iocoder.cn/pms/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[PMS 專案管理系統 yudao-module-pms - 表結構未匯入][參考 https://doc.iocoder.cn/pms/build/ 開啟]");
        }
        // 13. OA 協同辦公
        if (message.contains("oa_")) {
            log.error("[OA 協同辦公 yudao-module-oa - 表結構未匯入][參考 https://doc.iocoder.cn/oa/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[OA 協同辦公 yudao-module-oa - 表結構未匯入][參考 https://doc.iocoder.cn/oa/build/ 開啟]");
        }
        // 14. AI 大模型
        if (message.contains("ai1_")) {
            log.error("[AI Agent 平台（SpringAI） yudao-module-ai1-springai - 表結構未匯入][參考 https://cloud.iocoder.cn/ai/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[AI Agent 平台（SpringAI） yudao-module-ai1-springai - 表結構未匯入][參考 https://cloud.iocoder.cn/ai/build/ 開啟]");
        }
        // 15. IoT 物聯網
        if (message.contains("iot_")) {
            log.error("[IoT 物聯網 yudao-module-iot - 表結構未匯入][參考 https://doc.iocoder.cn/iot/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[IoT 物聯網 yudao-module-iot - 表結構未匯入][參考 https://doc.iocoder.cn/iot/build/ 開啟]");
        }
        // 16. IM 即時通訊
        if (message.contains("im_")) {
            log.error("[IM 即時通訊 yudao-module-im - 表結構未匯入][參考 https://doc.iocoder.cn/im/build/ 開啟]");
            return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                    "[IM 即時通訊 yudao-module-im - 表結構未匯入][參考 https://doc.iocoder.cn/im/build/ 開啟]");
        }
        return null;
    }

}
