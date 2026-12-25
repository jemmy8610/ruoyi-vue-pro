package cn.iocoder.yudao.module.system.api.social.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

/**
 * 取得小程式碼 Request DTO
 *
 * @author HUIHUI
 * @see <a href="https://developers.weixin.qq.com/miniprogram/dev/OpenApiDoc/qrcode-link/qr-code/getUnlimitedQRCode.html">取得不限制的小程式碼</a>
 */
@Data
public class SocialWxQrcodeReqDTO {

    /**
     * 頁面路徑不能攜帶引數（引數請放在scene欄位裡）
     */
    public static final String SCENE = "";
    /**
     * QR Code寬度
     */
    public static final Integer WIDTH = 430;
    /**
     * 自動配置線條顏色，如果顏色依然是黑色，則說明不建議配置主色調
     */
    public static final Boolean AUTO_COLOR = true;
    /**
     * 檢查 page 是否存在
     */
    public static final Boolean CHECK_PATH = true;
    /**
     * 是否需要透明底色
     *
     * hyaline 為 true 時，生成透明底色的小程式碼
     */
    public static final Boolean HYALINE = true;

    /**
     * 場景
     */
    @NotEmpty(message = "場景不能為空")
    private String scene;
    /**
     * 頁面路徑
     */
    @NotEmpty(message = "頁面路徑不能為空")
    private String path;
    /**
     * QR Code寬度
     */
    private Integer width;

    /**
     * 是否需要透明底色
     */
    private Boolean autoColor;
    /**
     * 是否檢查 page 是否存在
     */
    private Boolean checkPath;
    /**
     * 是否需要透明底色
     */
    private Boolean hyaline;

}
