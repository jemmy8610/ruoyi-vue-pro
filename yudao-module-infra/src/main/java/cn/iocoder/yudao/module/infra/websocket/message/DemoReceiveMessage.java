package cn.iocoder.yudao.module.infra.websocket.message;

import lombok.Data;

/**
 * 示例：server -> client 同步訊息
 *
 * @author 芋道原始碼
 */
@Data
public class DemoReceiveMessage {

    /**
     * 接收人的編號
     */
    private Long fromUserId;
    /**
     * 內容
     */
    private String text;

    /**
     * 是否單聊
     */
    private Boolean single;

}
