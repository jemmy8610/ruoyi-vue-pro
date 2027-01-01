package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelProperty;

/**
 * 桌號 Excel 匯入範本與匯入 VO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DeskImportExcelVO {

    @ExcelProperty("門店名稱")
    private String storeName;

    @ExcelProperty("樓層名稱")
    private String floorName;

    @ExcelProperty("桌號分類")
    private String categoryName;

    @ExcelProperty("桌號")
    private String number;

    @ExcelProperty("桌號名稱")
    private String name;

    @ExcelProperty("備註")
    private String remark;

    @ExcelProperty("狀態(啟用/停用)")
    private String statusText;

}
