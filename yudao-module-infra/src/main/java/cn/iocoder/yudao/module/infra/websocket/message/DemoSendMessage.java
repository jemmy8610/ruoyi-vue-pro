package cn.iocoder.yudao.module.infra.websocket.message;

import lombok.Data;

/**
 * 示例：client -> server 傳送訊息
 *
 * @author 芋道原始碼
 */
@Data
public class DemoSendMessage {

    /**
     * 傳送給誰
     *
     * 如果為空，說明傳送給所有人
     */
    private Long toUserId;
    /**
     * 內容
     */
    private String text;

}
