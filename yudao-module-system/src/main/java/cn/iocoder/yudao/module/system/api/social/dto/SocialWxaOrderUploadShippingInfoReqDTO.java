package cn.iocoder.yudao.module.system.api.social.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 小程式訂單上傳購物詳情
 *
 * @see <a href="https://developers.weixin.qq.com/miniprogram/dev/OpenApiDoc/shopping-order/normal-shopping-detail/uploadShoppingInfo.html">上傳購物詳情</a>
 * @author 芋道原始碼
 */
@Data
public class SocialWxaOrderUploadShippingInfoReqDTO {

    /**
     * 物流模式 - 實體物流配送採用快遞公司進行實體物流配送形式
     */
    public static final Integer LOGISTICS_TYPE_EXPRESS = 1;
    /**
     * 物流模式 - 虛擬商品，虛擬商品，例如話費充值，點卡等，無實體配送形式
     */
    public static final Integer LOGISTICS_TYPE_VIRTUAL = 3;
    /**
     * 物流模式 - 使用者自提
     */
    public static final Integer LOGISTICS_TYPE_PICK_UP = 4;

    /**
     * 支付者，支付者資訊(openid)
     */
    @NotEmpty(message = "支付者，支付者資訊(openid)不能為空")
    private String openid;

    /**
     * 原支付交易對應的微信訂單號
     */
    @NotEmpty(message = "原支付交易對應的微信訂單號不能為空")
    private String transactionId;

    /**
     * 物流模式
     */
    @NotNull(message = "物流模式不能為空")
    private Integer logisticsType;
    /**
     * 物流發貨單號
     */
    private String logisticsNo;
    /**
     * 物流公司編號
     *
     * @see <a href="https://developers.weixin.qq.com/miniprogram/dev/platform-capabilities/industry/express/business/express_search.html#%E8%8E%B7%E5%8F%96%E8%BF%90%E5%8A%9Bid%E5%88%97%E8%A1%A8get-delivery-list">物流查詢外掛簡介</a>
     */
    private String expressCompany;
    /**
     * 商品資訊
     */
    @NotEmpty(message = "商品資訊不能為空")
    private String itemDesc;
    /**
     * 收件人手機號碼
     */
    @NotEmpty(message = "收件人手機號碼")
    private String receiverContact;

}
