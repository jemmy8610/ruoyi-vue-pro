package cn.iocoder.yudao.module.system.enums.sms;

import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 使用者簡訊驗證碼傳送場景的列舉
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum SmsSceneEnum implements ArrayValuable<Integer> {

    MEMBER_LOGIN(1, "user-sms-login", "會員使用者 - 手機號碼登陸"),
    MEMBER_UPDATE_MOBILE(2, "user-update-mobile", "會員使用者 - 修改手機"),
    MEMBER_UPDATE_PASSWORD(3, "user-update-password", "會員使用者 - 修改密碼"),
    MEMBER_RESET_PASSWORD(4, "user-reset-password", "會員使用者 - 忘記密碼"),
    MEMBER_REGISTER(5, "user-sms-register", "會員使用者 - 手機號碼註冊"),

    ADMIN_MEMBER_LOGIN(21, "admin-sms-login", "後台使用者 - 手機號碼登入"),
    ADMIN_MEMBER_REGISTER(22, "admin-sms-register", "後台使用者 - 手機號碼註冊"),
    ADMIN_MEMBER_RESET_PASSWORD(23, "admin-reset-password", "後台使用者 - 忘記密碼");

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(SmsSceneEnum::getScene).toArray(Integer[]::new);

    /**
     * 驗證場景的編號
     */
    private final Integer scene;
    /**
     * 範本編碼
     */
    private final String templateCode;
    /**
     * 描述
     */
    private final String description;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static SmsSceneEnum getCodeByScene(Integer scene) {
        return ArrayUtil.firstMatch(sceneEnum -> sceneEnum.getScene().equals(scene),
                values());
    }

}
