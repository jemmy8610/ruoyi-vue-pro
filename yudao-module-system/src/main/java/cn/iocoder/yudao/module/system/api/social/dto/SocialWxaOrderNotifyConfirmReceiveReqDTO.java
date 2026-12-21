package cn.iocoder.yudao.module.system.api.social.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程式訂單上傳購物詳情
 *
 * @see <a href="https://developers.weixin.qq.com/miniprogram/dev/OpenApiDoc/shopping-order/normal-shopping-detail/uploadShoppingInfo.html">上傳購物詳情</a>
 * @author 芋道原始碼
 */
@Data
public class SocialWxaOrderNotifyConfirmReceiveReqDTO {

    /**
     * 原支付交易對應的微信訂單號
     */
    @NotEmpty(message = "原支付交易對應的微信訂單號不能為空")
    private String transactionId;

    /**
     * 快遞簽收時間
     */
    @NotNull(message = "快遞簽收時間不能為空")
    private LocalDateTime receivedTime;

}
