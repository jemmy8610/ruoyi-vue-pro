package cn.iocoder.yudao.module.system.api.social.dto;

import lombok.Data;


/**
 * 小程式訂閱訊息範本 Response DTO
 *
 * @author HUIHUI
 */
@Data
public class SocialWxaSubscribeTemplateRespDTO {

    /**
     * 範本編號
     */
    private String id;

    /**
     * 範本標題
     */
    private String title;

    /**
     * 範本內容
     */
    private String content;

    /**
     * 範本內容示例
     */
    private String example;

    /**
     * 範本型別
     *
     * 2：為一次性訂閱
     * 3：為長期訂閱
     */
    private Integer type;

}
