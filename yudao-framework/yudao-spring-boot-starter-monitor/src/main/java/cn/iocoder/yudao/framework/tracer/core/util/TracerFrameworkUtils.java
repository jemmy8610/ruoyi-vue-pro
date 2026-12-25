package cn.iocoder.yudao.framework.tracer.core.util;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 鏈路追蹤 Util
 *
 * @author 芋道原始碼
 */
public class TracerFrameworkUtils {

    /**
     * 將異常記錄到 Span 中，參考自 com.aliyuncs.utils.TraceUtils
     *
     * @param throwable 異常
     * @param span Span
     */
    public static void onError(Throwable throwable, Span span) {
        // 忽略無效 Span
        if (span == null || !span.getSpanContext().isValid()) {
            return;
        }
        // 標記異常狀態
        if (throwable == null) {
            span.setStatus(StatusCode.ERROR);
            return;
        }

        // 記錄異常事件
        span.recordException(throwable);
        String message = throwable.getCause() != null ? throwable.getCause().getMessage() : throwable.getMessage();
        span.setStatus(StatusCode.ERROR, message == null ? "" : message);
        // 記錄異常堆疊
        StringWriter sw = new StringWriter();
        throwable.printStackTrace(new PrintWriter(sw));
        span.setAttribute("error.stack", sw.toString());
    }

}
