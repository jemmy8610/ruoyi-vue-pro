package cn.iocoder.yudao.framework.web.core.handler;

import cn.iocoder.yudao.framework.common.biz.infra.logger.ApiErrorLogCommonApi;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.exc.InvalidDefinitionException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.INTERNAL_SERVER_ERROR;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_IMPLEMENTED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * {@link GlobalExceptionHandler} 的單元測試
 *
 * 重點驗證“表不存在”的識別：按 SQLState / 錯誤碼識別多種資料庫，其它 SQL 異常不會被當作表不存在；
 * 以及請求體讀取失敗時，客戶端引數結構錯誤返回 BAD_REQUEST，其它錯誤仍按系統異常處理
 *
 * @author 芋道原始碼
 */
public class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler globalExceptionHandler;

    private HttpServletRequest request;

    @BeforeEach
    public void setUp() {
        globalExceptionHandler = new GlobalExceptionHandler("test", mock(ApiErrorLogCommonApi.class));
        request = mock(HttpServletRequest.class);
    }

    @Test
    public void testDefaultExceptionHandler_tableNotExists_mysql() {
        // 準備引數
        Exception ex = new RuntimeException("nested exception",
                new SQLException("Table 'ruoyi-vue-pro.erp_product' doesn't exist", "42S02", 1146));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);
        // 斷言
        assertEquals(NOT_IMPLEMENTED.getCode(), result.getCode());
        assertTrue(result.getMsg().contains("yudao-module-erp"));
    }

    @Test
    public void testDefaultExceptionHandler_tableNotExists_postgresql() {
        // 準備引數：PostgreSQL 的文案不包含 doesn't exist，透過 SQLState 42P01 識別
        Exception ex = new RuntimeException("nested exception",
                new SQLException("ERROR: relation \"bpm_category\" does not exist", "42P01"));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);
        // 斷言
        assertEquals(NOT_IMPLEMENTED.getCode(), result.getCode());
        assertTrue(result.getMsg().contains("yudao-module-bpm"));
    }

    @Test
    public void testDefaultExceptionHandler_tableNotExists_noPrefixMatched() {
        // 準備引數：Oracle 的文案不包含表名，無法匹配模組字首，按系統異常處理
        Exception ex = new RuntimeException("nested exception",
                new SQLException("ORA-00942: table or view does not exist\n", "42000", 942));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);
        // 斷言
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
    }

    @Test
    public void testDefaultExceptionHandler_columnNotExists() {
        // 準備引數：列不存在，即使文案包含模組字首，也不是表不存在
        Exception ex = new RuntimeException("nested exception",
                new SQLException("ERROR: column \"xxx\" of relation \"bpm_category\" does not exist", "42703"));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);
        // 斷言
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
    }

    @Test
    public void testDefaultExceptionHandler_permissionDenied() {
        // 準備引數：許可權不足，不是表不存在
        Exception ex = new RuntimeException("nested exception",
                new SQLException("SELECT command denied to user 'u'@'localhost' for table 'erp_product'", "42000", 1142));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);
        // 斷言
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
    }

    @Test
    public void testDefaultExceptionHandler_permissionDeniedWithLegacyPhrase() {
        Exception ex = new RuntimeException("nested exception", new SQLException(
                "SELECT command denied to user 'doesn't exist'@'localhost' for table 'erp_product'",
                "42000", 1142));

        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request, ex);

        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
    }

    @Test
    public void testDefaultExceptionHandler_nullMessage() {
        // 呼叫
        CommonResult<?> result = globalExceptionHandler.defaultExceptionHandler(request,
                new RuntimeException((String) null));
        // 斷言
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
    }

    // ========== HttpMessageNotReadableException ==========

    @Test
    public void testHttpMessageNotReadable_mismatchedInput() {
        // 準備引數：Map 欄位傳了陣列，Jackson 丟擲 MismatchedInputException
        HttpMessageNotReadableException ex = buildNotReadableException(
                "{\"levels\":[{\"options\":[]}]}", new TypeReference<Map<String, List<Map<String, Map<String, Object>>>>>() {});
        assertInstanceOf(MismatchedInputException.class, ex.getCause());

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(ex);
        // 斷言
        assertEquals(BAD_REQUEST.getCode(), result.getCode());
        assertEquals("請求引數型別錯誤:levels[0].options", result.getMsg());
    }

    @Test
    public void testHttpMessageNotReadable_mismatchedInputRoot() {
        // 準備引數：請求體本身應該是物件，結果傳了陣列
        HttpMessageNotReadableException ex = buildNotReadableException("[]",
                new TypeReference<Map<String, Object>>() {});

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(ex);
        // 斷言
        assertEquals(BAD_REQUEST.getCode(), result.getCode());
        assertEquals("請求引數型別錯誤", result.getMsg());
    }

    @Test
    public void testHttpMessageNotReadable_invalidFormat() {
        // 準備引數：Integer 欄位傳了字串，InvalidFormatException 仍按原邏輯返回值
        HttpMessageNotReadableException ex = buildNotReadableException("{\"sort\":\"abc\"}",
                new TypeReference<Map<String, Integer>>() {});
        assertInstanceOf(InvalidFormatException.class, ex.getCause());

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(ex);
        // 斷言
        assertEquals(BAD_REQUEST.getCode(), result.getCode());
        assertEquals("請求引數型別錯誤:abc", result.getMsg());
    }

    @Test
    public void testHttpMessageNotReadable_bodyMissing() {
        // 準備引數
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "Required request body is missing: public void test()", mock(HttpInputMessage.class));

        // 呼叫
        CommonResult<?> result = globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(ex);
        // 斷言
        assertEquals(BAD_REQUEST.getCode(), result.getCode());
        assertEquals("請求引數型別錯誤: request body 缺失", result.getMsg());
    }

    @Test
    public void testHttpMessageNotReadable_otherErrors() {
        // 準備引數：JSON 語法錯誤、無法構造的型別（服務端定義問題），都不屬於 MismatchedInputException
        HttpMessageNotReadableException parseError = buildNotReadableException("{\"a\":}",
                new TypeReference<Map<String, Object>>() {});
        HttpMessageNotReadableException definitionError = buildNotReadableException("{}",
                new TypeReference<Runnable>() {});
        assertInstanceOf(StreamReadException.class, parseError.getCause());
        assertInstanceOf(InvalidDefinitionException.class, definitionError.getCause());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            // 呼叫，並斷言：仍按系統異常處理
            assertEquals(INTERNAL_SERVER_ERROR.getCode(),
                    globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(parseError).getCode());
            assertEquals(INTERNAL_SERVER_ERROR.getCode(),
                    globalExceptionHandler.methodArgumentTypeInvalidFormatExceptionHandler(definitionError).getCode());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    /**
     * 用真實的 Jackson 解析異常，構造 Spring 讀取請求體失敗的 HttpMessageNotReadableException
     */
    private static HttpMessageNotReadableException buildNotReadableException(String json, TypeReference<?> type) {
        JacksonException cause = assertThrows(JacksonException.class,
                () -> JsonMapper.builder().build().readValue(json, type));
        return new HttpMessageNotReadableException("JSON parse error: " + cause.getOriginalMessage(), cause,
                mock(HttpInputMessage.class));
    }

}
