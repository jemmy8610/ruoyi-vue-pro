package cn.iocoder.yudao.framework.web.core.handler;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.List;

/**
 * 全域性異常的 Content-Type 前處理器
 *
 * 問題：SSE 流式介面的 Accept 為 text/event-stream 時，{@link GlobalExceptionHandler} 返回的 {@link CommonResult}
 * 會因為內容協商失敗，丟擲 HttpMediaTypeNotAcceptableException 異常，最終轉發到 /error 地址；
 * 而 ERROR 轉發不會重新認證，導致被 Spring Security 錯誤地返回 401 未登入。
 * 詳見 <a href="https://gitee.com/zhijiantianya/yudao-cloud/issues/IDCO5D">https://gitee.com/zhijiantianya/yudao-cloud/issues/IDCO5D</a>
 *
 * 解決：在 {@link GlobalExceptionHandler} 處理異常前，預設 JSON 的 Content-Type，從而跳過內容協商，統一返回 {@link CommonResult}。
 * 注意：它不處理異常，返回 null 交給後續的 HandlerExceptionResolver 繼續處理
 *
 * @author 芋道原始碼
 */
public class GlobalExceptionContentTypeResolver implements HandlerExceptionResolver {

    /**
     * Jackson 可輸出的 JSON 型別，與 MappingJackson2HttpMessageConverter 預設支援的型別一致
     */
    private static final List<MediaType> JSON_MEDIA_TYPES = Arrays.asList(
            MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
                                         Object handler, Exception ex) {
        // 已經提交（例如說 SSE 已推送部分資料），或者已設定 Content-Type，或者不是僅接受 SSE 的請求，則保持原有的內容協商
        if (response.isCommitted() || response.getContentType() != null || !isAcceptSseOnly(request)) {
            return null;
        }
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        return null;
    }

    /**
     * 判斷客戶端是否僅接受 SSE 響應：Accept 包含 text/event-stream，且不包含 Jackson 可輸出的 JSON 型別
     *
     * 1. Accept 為空或格式不正確，返回 false，保持原有的內容協商
     * 2. Accept 包含 application/json、application/*+json（例如說 application/vnd.example+json）或通配型別，
     *    返回 false，由內容協商選擇對應的 JSON 型別
     * 3. Accept 不包含 text/event-stream（例如說 text/html），返回 false，保持原有的內容協商
     *
     * @param request 請求
     * @return 是否僅接受 SSE
     */
    private static boolean isAcceptSseOnly(HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        if (StrUtil.isBlank(accept)) {
            return false;
        }
        List<MediaType> mediaTypes;
        try {
            mediaTypes = MediaType.parseMediaTypes(accept);
        } catch (InvalidMediaTypeException ex) {
            return false;
        }
        return mediaTypes.stream().anyMatch(MediaType.TEXT_EVENT_STREAM::equalsTypeAndSubtype)
                && mediaTypes.stream().noneMatch(mediaType -> JSON_MEDIA_TYPES.stream().anyMatch(mediaType::isCompatibleWith));
    }

}
