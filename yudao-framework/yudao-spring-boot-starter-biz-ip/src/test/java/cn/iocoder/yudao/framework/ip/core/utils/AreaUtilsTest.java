package cn.iocoder.yudao.framework.ip.core.utils;


import cn.iocoder.yudao.framework.ip.core.Area;
import cn.iocoder.yudao.framework.ip.core.enums.AreaTypeEnum;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AreaUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class AreaUtilsTest {

    @Test
    public void testGetArea() {
        // 呼叫：北京
        Area area = AreaUtils.getArea(110100);
        // 斷言
        assertEquals(110100, area.getId());
        assertEquals("北京市", area.getName());
        assertEquals(AreaTypeEnum.CITY.getType(), area.getType());
        assertEquals(110000, area.getParent().getId());
        assertEquals(16, area.getChildren().size());
    }

    @Test
    public void testFormat() {
        assertEquals("北京市 北京市 朝陽區", AreaUtils.format(110105));
        assertEquals("中國", AreaUtils.format(1));
        assertEquals("蒙古", AreaUtils.format(2));
        // 中國臺灣省：省/市/區三級
        assertEquals("臺灣省 臺北市 中正區", AreaUtils.format(710101));
        // 自定義分隔符
        assertEquals("北京市/北京市/朝陽區", AreaUtils.format(110105, "/"));
        // 不存在的編號
        assertNull(AreaUtils.format(-1));
    }

    @Test
    public void testParseArea() {
        // 呼叫：透過路徑解析得到地區
        Area area = AreaUtils.parseArea("北京市/北京市/朝陽區");
        // 斷言
        assertNotNull(area);
        assertEquals(110105, area.getId());
        // 路徑不存在時返回 null
        assertNull(AreaUtils.parseArea("不存在/路徑"));
    }

    @Test
    public void testGetParentIdByType() {
        // 呼叫：朝陽區向上找省
        Integer provinceId = AreaUtils.getParentIdByType(110105, AreaTypeEnum.PROVINCE);
        // 斷言
        assertEquals(110000, provinceId);
        // 自身就是目標型別
        assertEquals(110000, AreaUtils.getParentIdByType(110000, AreaTypeEnum.PROVINCE));
        // 不存在的編號返回 null
        assertNull(AreaUtils.getParentIdByType(-1, AreaTypeEnum.PROVINCE));
    }

    @Test
    public void testGetByType() {
        // 呼叫：取得所有省份
        List<Area> provinces = AreaUtils.getByType(AreaTypeEnum.PROVINCE, area -> area);
        // 斷言：包含北京、臺灣、香港、澳門
        assertTrue(provinces.stream().anyMatch(area -> "北京市".equals(area.getName())));
        assertTrue(provinces.stream().anyMatch(area -> "臺灣省".equals(area.getName())));
        assertTrue(provinces.stream().anyMatch(area -> "香港特別行政區".equals(area.getName())));
        assertTrue(provinces.stream().anyMatch(area -> "澳門特別行政區".equals(area.getName())));
    }

}
