package cn.iocoder.yudao.framework.security.core;

import cn.hutool.core.map.MapUtil;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 登入使用者資訊
 *
 * @author 芋道原始碼
 */
@Data
public class LoginUser {

    public static final String INFO_KEY_NICKNAME = "nickname";
    public static final String INFO_KEY_DEPT_ID = "deptId";

    /**
     * 使用者編號
     */
    private Long id;
    /**
     * 使用者型別
     *
     * 關聯 {@link UserTypeEnum}
     */
    private Integer userType;
    /**
     * 額外的使用者資訊
     */
    private Map<String, String> info;
    /**
     * 租戶編號
     */
    private Long tenantId;
    /**
     * 授權範圍
     */
    private List<String> scopes;
    /**
     * 過期時間
     */
    private LocalDateTime expiresTime;

    // ========== 上下文 ==========
    /**
     * 上下文欄位，不進行持久化
     *
     * 1. 用於基於 LoginUser 維度的臨時快取
     */
    @JsonIgnore
    private Map<String, Object> context;
    /**
     * 訪問的租戶編號
     */
    private Long visitTenantId;

    public void setContext(String key, Object value) {
        if (context == null) {
            context = new HashMap<>();
        }
        context.put(key, value);
    }

    public <T> T getContext(String key, Class<T> type) {
        return MapUtil.get(context, key, type);
    }

}
