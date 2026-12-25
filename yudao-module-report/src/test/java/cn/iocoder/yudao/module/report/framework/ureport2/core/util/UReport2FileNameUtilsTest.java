package cn.iocoder.yudao.module.report.framework.ureport2.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link UReport2FileNameUtils} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class UReport2FileNameUtilsTest {

    @Test
    public void testNormalize_null() {
        assertNull(UReport2FileNameUtils.normalize(null));
    }

    @Test
    public void testNormalize_trailingSpace() {
        // 去掉尾部的 ASCII 空格，與 MySQL PAD SPACE 的比較規則一致
        assertEquals("demo.ureport.xml", UReport2FileNameUtils.normalize("demo.ureport.xml "));
        assertEquals("demo.ureport.xml", UReport2FileNameUtils.normalize("demo.ureport.xml   "));
        // 包含儲存字首的名稱
        assertEquals("db:demo.ureport.xml", UReport2FileNameUtils.normalize("db:demo.ureport.xml  "));
    }

    @Test
    public void testNormalize_leadingSpace() {
        // 開頭的空格保留
        assertEquals(" demo.ureport.xml", UReport2FileNameUtils.normalize(" demo.ureport.xml"));
        assertEquals(" demo.ureport.xml", UReport2FileNameUtils.normalize(" demo.ureport.xml "));
    }

    @Test
    public void testNormalize_otherWhitespace() {
        // 製表符等其它空白字元保留，只去掉其後的 ASCII 空格
        assertEquals("demo.ureport.xml\t", UReport2FileNameUtils.normalize("demo.ureport.xml\t"));
        assertEquals("demo.ureport.xml\t", UReport2FileNameUtils.normalize("demo.ureport.xml\t "));
        assertEquals("demo.ureport.xml\u3000", UReport2FileNameUtils.normalize("demo.ureport.xml\u3000"));
    }

    @Test
    public void testNormalize_allSpace() {
        assertEquals("", UReport2FileNameUtils.normalize("   "));
        assertEquals("", UReport2FileNameUtils.normalize(""));
    }

    @Test
    public void testNormalize_unchanged() {
        // 不需要規範化時，返回原物件；大小寫不變
        String name = "Demo.UReport.xml";
        assertSame(name, UReport2FileNameUtils.normalize(name));
    }

    @Test
    public void testAddPrefix() {
        assertEquals("db:demo.ureport.xml", UReport2FileNameUtils.addPrefix("demo.ureport.xml"));
    }

    @Test
    public void testRemovePrefix() {
        // 包含儲存字首
        assertEquals("demo.ureport.xml", UReport2FileNameUtils.removePrefix("db:demo.ureport.xml"));
        // 不包含儲存字首、大小寫不一致：原樣返回
        assertEquals("demo.ureport.xml", UReport2FileNameUtils.removePrefix("demo.ureport.xml"));
        assertEquals("DB:demo.ureport.xml", UReport2FileNameUtils.removePrefix("DB:demo.ureport.xml"));
    }

}
