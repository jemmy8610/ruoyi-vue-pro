package cn.iocoder.yudao.framework.apilog.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 操作日誌的操作型別
 *
 * @author ruoyi
 */
@Getter
@AllArgsConstructor
public enum OperateTypeEnum {

    /**
     * 查詢
     */
    GET(1),
    /**
     * 新增
     */
    CREATE(2),
    /**
     * 修改
     */
    UPDATE(3),
    /**
     * 刪除
     */
    DELETE(4),
    /**
     * 匯出
     */
    EXPORT(5),
    /**
     * 匯入
     */
    IMPORT(6),
    /**
     * 其它
     *
     * 在無法歸類時，可以選擇使用其它。因為還有操作名可以進一步標識
     */
    OTHER(0);

    /**
     * 型別
     */
    private final Integer type;

}
