package cn.iocoder.yudao.module.infra.enums.codegen;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 程式碼產生器的欄位 HTML 展示列舉
 */
@AllArgsConstructor
@Getter
public enum CodegenColumnHtmlTypeEnum {

    INPUT("input"), // 文字框
    TEXTAREA("textarea"), // 文字域
    SELECT("select"), // 下拉框
    RADIO("radio"), // 單選框
    CHECKBOX("checkbox"), // 核取方塊
    DATETIME("datetime"), // 日期控制元件
    IMAGE_UPLOAD("imageUpload"), // 上傳圖片
    FILE_UPLOAD("fileUpload"), // 上傳檔案
    EDITOR("editor"), // 富文字控制元件
    ;

    /**
     * 條件
     */
    private final String type;

}
