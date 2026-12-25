package cn.iocoder.yudao.framework.common.util.monitor;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;

/**
 * 鏈路追蹤工具類
 *
 * 考慮到每個 starter 都需要用到該工具類，所以放到 common 模組下的 util 包下
 *
 * @author 芋道原始碼
 */
public class TracerUtils {

    /**
     * 私有化構造方法
     */
    private TracerUtils() {
    }

    /**
     * 獲得鏈路追蹤編號，直接返回 OpenTelemetry 的 TraceId。
     * 如果不存在的話為空字串！！！
     *
     * @return 鏈路追蹤編號
     */
    public static String getTraceId() {
        SpanContext context = Span.current().getSpanContext();
        return context.isValid() ? context.getTraceId() : "";
    }

}
