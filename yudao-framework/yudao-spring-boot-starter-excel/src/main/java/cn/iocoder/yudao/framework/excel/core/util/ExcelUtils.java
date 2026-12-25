package cn.iocoder.yudao.framework.excel.core.util;

import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.framework.excel.core.handler.ColumnWidthMatchStyleStrategy;
import cn.iocoder.yudao.framework.excel.core.handler.SelectSheetWriteHandler;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.context.AnalysisContext;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.converters.longconverter.LongStringConverter;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.read.listener.ReadListener;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Excel 工具類
 *
 * @author 芋道原始碼
 */
public class ExcelUtils {

    /**
     * Long 轉 String 的轉換器，避免 Long 型別丟失精度
     *
     * 參考 https://t.zsxq.com/a0w1V 帖子：Fesod 寫入 xlsx 時，按 supportExcelTypeKey 為 null 查詢全域性轉換器，
     * 所以需要返回 null，否則 registerConverter 的 LongStringConverter 不生效。關聯 https://github.com/apache/fesod/issues/648
     */
    private static final Converter<Long> LONG_STRING_CONVERTER = new LongStringConverter() {

        @Override
        public CellDataTypeEnum supportExcelTypeKey() {
            return null;
        }

    };

    /**
     * 將列表以 Excel 響應給前端
     *
     * @param response  響應
     * @param filename  檔名
     * @param sheetName Excel sheet 名
     * @param head      Excel head 頭
     * @param data      資料列表哦
     * @param <T>       泛型，保證 head 和 data 型別的一致性
     * @throws IOException 寫入失敗的情況
     */
    public static <T> void write(HttpServletResponse response, String filename, String sheetName,
                                 Class<T> head, List<T> data) throws IOException {
        // 輸出 Excel
        FesodSheet.write(response.getOutputStream(), head)
                .autoCloseStream(false) // 不要自動關閉，交給 Servlet 自己處理
                .registerWriteHandler(new ColumnWidthMatchStyleStrategy()) // 基於 column 長度，自動適配。最大 255 寬度
                .registerWriteHandler(new SelectSheetWriteHandler(head)) // 基於固定 sheet 實現下拉框
                .registerConverter(LONG_STRING_CONVERTER) // 避免 Long 型別丟失精度
                .sheet(sheetName).doWrite(data);
        // 設定 header 和 contentType。寫在最後的原因是，避免報錯時，響應 contentType 已經被修改了
        response.addHeader("Content-Disposition", "attachment;filename=" + HttpUtils.encodeUtf8(filename));
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
    }

    /**
     * 將動態表頭和資料以 Excel 響應給前端
     *
     * @param response 響應
     * @param filename 檔名
     * @param sheetName Excel sheet 名
     * @param head Excel head 頭
     * @param data 資料列表
     * @throws IOException 寫入失敗的情況
     */
    public static void write(HttpServletResponse response, String filename, String sheetName,
                             List<List<String>> head, List<List<Object>> data) throws IOException {
        // 輸出 Excel
        FesodSheet.write(response.getOutputStream())
                .autoCloseStream(false) // 不要自動關閉，交給 Servlet 自己處理
                .registerWriteHandler(new ColumnWidthMatchStyleStrategy()) // 基於 column 長度，自動適配。最大 255 寬度
                .registerConverter(LONG_STRING_CONVERTER) // 避免 Long 型別丟失精度
                .head(head).sheet(sheetName).doWrite(data);
        // 設定 header 和 contentType。寫在最後的原因是，避免報錯時，響應 contentType 已經被修改了
        response.addHeader("Content-Disposition", "attachment;filename=" + HttpUtils.encodeUtf8(filename));
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
    }

    public static <T> List<T> read(MultipartFile file, Class<T> head) throws IOException {
        if (file == null || file.isEmpty()) {
            return Collections.emptyList();
        }
        // 參考 https://t.zsxq.com/zM77F 帖子，增加 try 處理，相容 windows 場景
        try (InputStream inputStream = file.getInputStream()) {
            return FesodSheet.read(inputStream, head, null)
                    .autoCloseStream(false) // 不要自動關閉，交給 Servlet 自己處理
                    .doReadAllSync();
        }
    }

    /**
     * 讀取指定數量以內的 Excel 資料，達到上限後停止繼續解析。
     *
     * @param file Excel 檔案，可為空
     * @param head Excel 表頭型別
     * @param maxRowCount 最大讀取行數
     * @return Excel 資料
     */
    public static <T> List<T> read(MultipartFile file, Class<T> head, int maxRowCount) throws IOException {
        if (file == null || file.isEmpty()) {
            return Collections.emptyList();
        }
        if (maxRowCount <= 0) {
            throw new IllegalArgumentException("maxRowCount must be greater than 0");
        }
        List<T> rows = new ArrayList<>(Math.min(maxRowCount, 1024));
        try (InputStream inputStream = file.getInputStream()) {
            FesodSheet.read(inputStream, head, new ReadListener<T>() {

                @Override
                public void invoke(T data, AnalysisContext context) {
                    rows.add(data);
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    // 無需處理
                }

                @Override
                public boolean hasNext(AnalysisContext context) {
                    return rows.size() < maxRowCount;
                }

            }).autoCloseStream(false).doReadAll();
        }
        return rows;
    }

    /**
     * 讀取動態表頭 Excel 資料
     *
     * @param file Excel 檔案，可為空
     * @return 按列下標儲存的行資料
     * @throws IOException 讀取失敗
     */
    public static List<Map<Integer, String>> read(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return Collections.emptyList();
        }
        // 參考 https://t.zsxq.com/zM77F 帖子，增加 try 處理，相容 windows 場景
        try (InputStream inputStream = file.getInputStream()) {
            return FesodSheet.read(inputStream)
                    .autoCloseStream(false) // 不要自動關閉，交給 Servlet 自己處理
                    .headRowNumber(1)
                    .sheet()
                    .doReadSync();
        }
    }

}
