package cn.iocoder.yudao.module.infra.enums.codegen;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 程式碼產生的前端型別列舉
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum CodegenFrontTypeEnum {

    VUE2_ELEMENT_UI(10), // Vue2 Element UI 標準範本

    VUE3_ELEMENT_PLUS(20), // Vue3 Element Plus 標準範本

    VUE3_VBEN2_ANTD_SCHEMA(30), // Vue3 VBEN2 + ANTD + Schema 範本

    VUE3_VBEN5_ANTD_SCHEMA(40), // Vue3 VBEN5 + ANTD + schema 範本
    VUE3_VBEN5_ANTD_GENERAL(41), // Vue3 VBEN5 + ANTD 標準範本

    VUE3_VBEN5_ANTDV_NEXT_SCHEMA(42), // Vue3 VBEN5 + Antdv Next + schema 範本
    VUE3_VBEN5_ANTDV_NEXT_GENERAL(43), // Vue3 VBEN5 + Antdv Next 標準範本

    VUE3_VBEN5_EP_SCHEMA(50), // Vue3 VBEN5 + EP + schema 範本
    VUE3_VBEN5_EP_GENERAL(51), // Vue3 VBEN5 + EP 標準範本

    VUE3_ADMIN_UNIAPP_WOT(60), // Vue3 Admin + Uniapp + WOT 標準範本
    ;

    /**
     * 型別
     */
    private final Integer type;

}
