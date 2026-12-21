package cn.iocoder.yudao.module.system.enums;

/**
 * System 操作日誌列舉
 * 目的：統一管理，也減少 Service 裡各種“複雜”字串
 *
 * @author 芋道原始碼
 */
public interface LogRecordConstants {

    // ======================= SYSTEM_USER 使用者 =======================

    String SYSTEM_USER_TYPE = "SYSTEM 使用者";
    String SYSTEM_USER_CREATE_SUB_TYPE = "建立使用者";
    String SYSTEM_USER_CREATE_SUCCESS = "建立了使用者【{{#user.nickname}}】";
    String SYSTEM_USER_UPDATE_SUB_TYPE = "更新使用者";
    String SYSTEM_USER_UPDATE_SUCCESS = "更新了使用者【{{#user.nickname}}】: {_DIFF{#updateReqVO}}";
    String SYSTEM_USER_DELETE_SUB_TYPE = "刪除使用者";
    String SYSTEM_USER_DELETE_SUCCESS = "刪除了使用者【{{#user.nickname}}】";
    String SYSTEM_USER_UPDATE_PASSWORD_SUB_TYPE = "重置使用者密碼";
    String SYSTEM_USER_UPDATE_PASSWORD_SUCCESS = "重置了使用者【{{#nickname}}】的密碼";

    // ======================= SYSTEM_ROLE 角色 =======================

    String SYSTEM_ROLE_TYPE = "SYSTEM 角色";
    String SYSTEM_ROLE_CREATE_SUB_TYPE = "建立角色";
    String SYSTEM_ROLE_CREATE_SUCCESS = "建立了角色【{{#role.name}}】";
    String SYSTEM_ROLE_UPDATE_SUB_TYPE = "更新角色";
    String SYSTEM_ROLE_UPDATE_SUCCESS = "更新了角色【{{#role.name}}】: {_DIFF{#updateReqVO}}";
    String SYSTEM_ROLE_DELETE_SUB_TYPE = "刪除角色";
    String SYSTEM_ROLE_DELETE_SUCCESS = "刪除了角色【{{#role.name}}】";

}
