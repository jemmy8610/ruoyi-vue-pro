package cn.iocoder.yudao.module.system.dal.redis;

import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;

/**
 * System Redis Key 列舉類
 *
 * @author 芋道原始碼
 */
public interface RedisKeyConstants {

    /**
     * 掃碼登入的臨時記錄
     * <p>
     * KEY 格式：auth_qrcode:{qrcodeId}，有租戶上下文時追加 :{tenantId}
     * VALUE 資料型別：Hash，status、userId、secretHash；固定 180 秒過期
     */
    String AUTH_QRCODE = "auth_qrcode:%s";

    /**
     * 指定部門的所有子部門編號陣列的快取
     * <p>
     * KEY 格式：dept_children_ids:{id}
     * VALUE 資料型別：String 子部門編號集合
     */
    String DEPT_CHILDREN_ID_LIST = "dept_children_ids";

    /**
     * 角色的快取
     * <p>
     * KEY 格式：role:{id}
     * VALUE 資料型別：String 角色資訊
     */
    String ROLE = "role";

    /**
     * 使用者擁有的角色編號的快取
     * <p>
     * KEY 格式：user_role_ids:{userId}
     * VALUE 資料型別：String 角色編號集合
     */
    String USER_ROLE_ID_LIST = "user_role_ids";

    /**
     * 擁有指定選單的角色編號的快取
     * <p>
     * KEY 格式：menu_role_ids:{menuId}
     * VALUE 資料型別：String 角色編號集合
     */
    String MENU_ROLE_ID_LIST = "menu_role_ids";

    /**
     * 擁有許可權對應的選單編號陣列的快取
     * <p>
     * KEY 格式：permission_menu_ids:{permission}
     * VALUE 資料型別：String 選單編號陣列
     */
    String PERMISSION_MENU_ID_LIST = "permission_menu_ids";

    /**
     * OAuth2 客戶端的快取
     * <p>
     * KEY 格式：oauth_client:{id}
     * VALUE 資料型別：String 客戶端資訊
     */
    String OAUTH_CLIENT = "oauth_client";

    /**
     * 訪問令牌的快取
     * <p>
     * KEY 格式：oauth2_access_token:{token}
     * VALUE 資料型別：String 訪問令牌資訊 {@link OAuth2AccessTokenDO}
     * <p>
     * 由於動態過期時間，使用 RedisTemplate 操作
     */
    String OAUTH2_ACCESS_TOKEN = "oauth2_access_token:%s";

    /**
     * 站內信模版的快取
     * <p>
     * KEY 格式：notify_template:{code}
     * VALUE 資料格式：String 模版資訊
     */
    String NOTIFY_TEMPLATE = "notify_template";

    /**
     * 郵件帳號的快取
     * <p>
     * KEY 格式：mail_account:{id}
     * VALUE 資料格式：String 帳號資訊
     */
    String MAIL_ACCOUNT = "mail_account";

    /**
     * 郵件模版的快取
     * <p>
     * KEY 格式：mail_template:{code}
     * VALUE 資料格式：String 模版資訊
     */
    String MAIL_TEMPLATE = "mail_template";

    /**
     * 簡訊模版的快取
     * <p>
     * KEY 格式：sms_template:{id}
     * VALUE 資料格式：String 模版資訊
     */
    String SMS_TEMPLATE = "sms_template";

    /**
     * 簡訊驗證碼校驗次數的快取
     * <p>
     * KEY 格式：sms_code_validate_count:{id}
     * VALUE 資料型別：String 已預佔的校驗次數
     */
    String SMS_CODE_VALIDATE_COUNT = "sms_code_validate_count:%d";
    /**
     * 簡訊驗證碼 IP 每日傳送數量的快取
     * <p>
     * KEY 格式：sms_code_send_ip_count:{date}:{ip}
     * VALUE 資料型別：String 當日傳送數量
     */
    String SMS_CODE_SEND_IP_COUNT = "sms_code_send_ip_count:%s:%s";
    /**
     * 簡訊驗證碼 IP 每小時傳送數量的快取
     * <p>
     * KEY 格式：sms_code_send_ip_hour_count:{yyyyMMddHH}:{ip}
     * VALUE 資料型別：String 當前小時傳送數量
     */
    String SMS_CODE_SEND_IP_HOUR_COUNT = "sms_code_send_ip_hour_count:%s:%s";

    /**
     * 小程式訂閱模版的快取
     *
     * KEY 格式：wxa_subscribe_template:{userType}
     * VALUE 資料格式 String, 模版資訊
     */
    String WXA_SUBSCRIBE_TEMPLATE = "wxa_subscribe_template";

}
