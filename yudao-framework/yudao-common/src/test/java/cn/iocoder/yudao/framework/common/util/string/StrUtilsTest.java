package cn.iocoder.yudao.framework.common.util.string;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link StrUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class StrUtilsTest {

    @Test
    public void testMaskName() {
        // 呼叫，並斷言：保留首字，其餘每個字替換為 *，單字姓名為首字加 *
        assertEquals("張*", StrUtils.maskName("張三"));
        assertEquals("張*", StrUtils.maskName("張"));
        assertEquals("歐***", StrUtils.maskName("歐陽娜娜"));
        // 呼叫，並斷言：去除首尾空白
        assertEquals("李*", StrUtils.maskName("  李四 "));
        // 呼叫，並斷言：按碼點擷取，不拆開代理對
        assertEquals("𠮷*", StrUtils.maskName("𠮷野"));
        // 呼叫，並斷言：為空時返回空字串
        assertEquals("", StrUtils.maskName(null));
        assertEquals("", StrUtils.maskName(" "));
    }

}
