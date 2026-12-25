package cn.iocoder.yudao.module.report.service.ajreport.document.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AJ 資料報表匯出、列印的結果：檔案內容和檔名
 *
 * @author 芋道原始碼
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AjDocumentExportBO {

    /**
     * 檔名，如 {reportCode}.xlsx、{reportCode}.pdf、{reportCode}.docx
     */
    private String fileName;
    /**
     * 檔案內容
     */
    private byte[] content;
    /**
     * 檔案的 Content-Type
     *
     * 列舉 {@link cn.iocoder.yudao.framework.common.enums.ContentTypeEnum} 的 type
     */
    private String contentType;

}
