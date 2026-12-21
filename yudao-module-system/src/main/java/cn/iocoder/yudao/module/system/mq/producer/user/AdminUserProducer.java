package cn.iocoder.yudao.module.system.mq.producer.user;

import cn.iocoder.yudao.module.system.api.message.user.AdminUserProfileUpdateMessage;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 管理員使用者 Producer
 *
 * @author 芋道原始碼
 */
@Slf4j
@Component
public class AdminUserProducer {

    @Resource
    private ApplicationContext applicationContext;

    /**
     * 傳送 {@link AdminUserProfileUpdateMessage} 訊息
     *
     * @param userId   使用者編號
     * @param nickname 變更後的暱稱（無變更傳 null）
     * @param avatar   變更後的頭像（無變更傳 null）
     */
    public void sendUserProfileUpdateMessage(Long userId, String nickname, String avatar) {
        applicationContext.publishEvent(new AdminUserProfileUpdateMessage()
                .setUserId(userId).setNickname(nickname).setAvatar(avatar));
    }

}
