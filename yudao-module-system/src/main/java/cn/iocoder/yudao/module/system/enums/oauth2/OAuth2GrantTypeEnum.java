package cn.iocoder.yudao.module.system.enums.oauth2;

import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OAuth2 授權型別（模式）的列舉
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum OAuth2GrantTypeEnum implements ArrayValuable<String> {

    PASSWORD("password"), // 密碼模式
    AUTHORIZATION_CODE("authorization_code"), // 授權碼模式
    IMPLICIT("implicit"), // 簡化模式
    CLIENT_CREDENTIALS("client_credentials"), // 客戶端模式
    REFRESH_TOKEN("refresh_token"), // 重新整理模式
    ;

    public static final String[] ARRAYS = Arrays.stream(values()).map(OAuth2GrantTypeEnum::getGrantType).toArray(String[]::new);

    private final String grantType;

    public static OAuth2GrantTypeEnum getByGrantType(String grantType) {
        return ArrayUtil.firstMatch(o -> o.getGrantType().equals(grantType), values());
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

}
