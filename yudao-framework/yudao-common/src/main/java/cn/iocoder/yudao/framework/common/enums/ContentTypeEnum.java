package cn.iocoder.yudao.framework.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 內容型別（Content-Type、MIME）列舉
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum ContentTypeEnum {

    OCTET_STREAM("application/octet-stream", "二進位制流"),
    PDF("application/pdf", "PDF 文件"),
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word 文件"),

    PNG("image/png", "PNG 圖片"),
    JPEG("image/jpeg", "JPEG 圖片"),
    GIF("image/gif", "GIF 圖片"),
    BMP("image/bmp", "BMP 圖片");

    /**
     * 型別，如 application/pdf
     */
    private final String type;
    /**
     * 型別名
     */
    private final String name;

}
