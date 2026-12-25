package cn.iocoder.yudao.module.system.enums.notify;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 通知範本型別列舉
 *
 * @author HUIHUI
 */
@Getter
@AllArgsConstructor
public enum NotifyTemplateTypeEnum {

    /**
     * 系統訊息
     */
    SYSTEM_MESSAGE(2),
    /**
     * 通知訊息
     */
    NOTIFICATION_MESSAGE(1);

    private final Integer type;

}
