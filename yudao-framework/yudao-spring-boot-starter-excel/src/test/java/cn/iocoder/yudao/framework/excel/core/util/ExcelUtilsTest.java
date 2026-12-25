package cn.iocoder.yudao.framework.excel.core.util;

import cn.hutool.core.collection.ListUtil;
import cn.iocoder.yudao.framework.common.biz.system.dict.DictDataCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import cn.iocoder.yudao.framework.dict.core.DictFrameworkUtils;
import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.annotations.ExcelColumnSelect;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import lombok.Data;
import lombok.experimental.Accessors;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * {@link ExcelUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class ExcelUtilsTest extends BaseMockitoUnitTest {

    private static final String DICT_TYPE = "test_status";

    @Mock
    private DictDataCommonApi dictDataApi;

    @BeforeEach
    public void setUp() {
        DictFrameworkUtils.init(dictDataApi);
        DictFrameworkUtils.clearCache();
    }

    /**
     * 欄位未配置 converter 的 Long 編號，需要匯出為文字，避免丟失精度
     */
    @Test
    public void testWrite_class() throws Exception {
        // mock 資料
        mockDictDatas();
        // 準備引數
        MockHttpServletResponse response = new MockHttpServletResponse();
        List<TestUser> list = Arrays.asList(
                new TestUser().setId(1981234567890123456L).setAge(18).setStatus(0),
                new TestUser().setId(Long.MAX_VALUE).setAge(20).setStatus(1));

        // 呼叫
        ExcelUtils.write(response, "使用者.xls", "資料", TestUser.class, list);
        // 斷言
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("資料");
            // 斷言 Long 編號
            assertStringCell("1981234567890123456", sheet.getRow(1).getCell(0));
            assertStringCell("9223372036854775807", sheet.getRow(2).getCell(0));
            // 斷言普通數值
            assertNumericCell(18, sheet.getRow(1).getCell(1));
            assertNumericCell(20, sheet.getRow(2).getCell(1));
            // 斷言字典轉換
            assertStringCell("開啟", sheet.getRow(1).getCell(2));
            assertStringCell("關閉", sheet.getRow(2).getCell(2));
            // 斷言下拉框
            assertNotNull(workbook.getSheet("字典sheet"));
            assertEquals(1, sheet.getDataValidations().size());
            // 斷言列寬：19 位 Long 字串，加上 2 個字元的留白
            assertEquals((19 + 2) * 256, sheet.getColumnWidth(0));
        }
    }

    @Test
    public void testWrite_dynamicHead() throws Exception {
        // 準備引數
        MockHttpServletResponse response = new MockHttpServletResponse();
        List<List<String>> head = Arrays.asList(Collections.singletonList("編號"), Collections.singletonList("年齡"));
        List<List<Object>> list = Arrays.asList(
                Arrays.asList(1981234567890123456L, 18),
                Arrays.asList(Long.MAX_VALUE, 20));

        // 呼叫
        ExcelUtils.write(response, "使用者.xls", "資料", head, list);
        // 斷言
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("資料");
            assertStringCell("編號", sheet.getRow(0).getCell(0));
            // 斷言 Long 編號
            assertStringCell("1981234567890123456", sheet.getRow(1).getCell(0));
            assertStringCell("9223372036854775807", sheet.getRow(2).getCell(0));
            // 斷言普通數值
            assertNumericCell(18, sheet.getRow(1).getCell(1));
            assertNumericCell(20, sheet.getRow(2).getCell(1));
        }
    }

    @Test
    public void testRead_maxRowCount() throws Exception {
        // mock 資料
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        FesodSheet.write(outputStream, TestRow.class).sheet().doWrite(Arrays.asList(
                new TestRow("員工一"), new TestRow("員工二"), new TestRow("員工三")));
        MockMultipartFile file = new MockMultipartFile(
                "file", "employees.xlsx", null, outputStream.toByteArray());

        // 呼叫
        List<TestRow> rows = ExcelUtils.read(file, TestRow.class, 2);

        // 斷言
        assertEquals(2, rows.size());
        assertEquals("員工一", rows.get(0).getName());
        assertEquals("員工二", rows.get(1).getName());
    }

    private void mockDictDatas() {
        List<DictDataRespDTO> dictDatas = ListUtil.of(
                randomPojo(DictDataRespDTO.class, o -> o.setDictType(DICT_TYPE).setValue("0").setLabel("開啟")),
                randomPojo(DictDataRespDTO.class, o -> o.setDictType(DICT_TYPE).setValue("1").setLabel("關閉"))
        );
        when(dictDataApi.getDictDataList(eq(DICT_TYPE))).thenReturn(dictDatas);
    }

    private static void assertStringCell(String expected, Cell cell) {
        assertEquals(CellType.STRING, cell.getCellType());
        assertEquals(expected, cell.getStringCellValue());
    }

    private static void assertNumericCell(double expected, Cell cell) {
        assertEquals(CellType.NUMERIC, cell.getCellType());
        assertEquals(expected, cell.getNumericCellValue());
    }

    @Data
    @Accessors(chain = true)
    public static class TestUser {

        @ExcelProperty("編號")
        private Long id;

        @ExcelProperty("年齡")
        private Integer age;

        @ExcelProperty(value = "狀態", converter = DictConvert.class)
        @DictFormat(DICT_TYPE)
        @ExcelColumnSelect(dictType = DICT_TYPE)
        private Integer status;

    }

    public static class TestRow {

        @ExcelProperty("姓名")
        private String name;

        public TestRow() {
        }

        public TestRow(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

    }

}
