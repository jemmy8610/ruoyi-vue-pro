package cn.iocoder.yudao.framework.sse.core.sender.local;

import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import cn.iocoder.yudao.framework.sse.core.message.SseMessage;
import cn.iocoder.yudao.framework.sse.core.sender.SseMessageSender;

/**
 * 本地的 {@link SseMessageSender} 實現類
 *
 * 注意：僅僅適合單機場景！！！
 *
 * @author 芋道原始碼
 */
public class LocalSseMessageSender extends SseMessageSender {

    public LocalSseMessageSender(SseEmitterSessionManager sessionManager, long sendTimeoutMillis, int maxSendFailures) {
        super(sessionManager, sendTimeoutMillis, maxSendFailures);
    }

    @Override
    protected void doPublish(SseMessage message) {
        deliver(message);
    }

}
