package cn.iocoder.yudao.framework.sse.core.session;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * SSE 服務端主動斷開連線的原因列舉，透過 close 事件下發 {@link #name()}
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum SseCloseReasonEnum {

    REPLACED(false, "同一客戶端重新連線，舊連線被替換"),
    CLIENT_CLOSE(false, "客戶端主動關閉"),
    SHUTDOWN(true, "服務端停機，請重連其它節點"),
    TOKEN_INVALID(false, "訪問權杖已失效，請重新登入");

    /**
     * 客戶端是否應該自動重連
     */
    private final boolean reconnect;
    /**
     * 描述
     */
    private final String description;

}
