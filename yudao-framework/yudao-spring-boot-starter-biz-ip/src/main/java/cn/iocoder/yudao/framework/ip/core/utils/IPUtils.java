package cn.iocoder.yudao.framework.ip.core.utils;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.iocoder.yudao.framework.ip.core.Area;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.lionsoul.ip2region.xdb.Searcher;

/**
 * IP 工具類
 *
 * IP 資料來源來自 ip2region.xdb 精簡版，基於 <a href="https://gitee.com/zhijiantianya/ip2region"/> 專案
 *
 * @author wanglhup
 */
@Slf4j
@UtilityClass
public class IPUtils {

    /**
     * IP 查詢器，啟動載入到記憶體中
     */
    private static Searcher SEARCHER;

    static {
        init();
    }

    /**
     * 初始化
     */
    private static void init() {
        try {
            long now = System.currentTimeMillis();
            byte[] bytes = ResourceUtil.readBytes("ip2region.xdb");
            SEARCHER = Searcher.newWithBuffer(bytes);
            log.info("啟動載入 IPUtils 成功，耗時 ({}) 毫秒", System.currentTimeMillis() - now);
        } catch (Exception e) {
            throw new RuntimeException("IPUtils 初始化失敗", e);
        }
    }

    /**
     * 查詢 IP 對應的地區編號
     *
     * @param ip IP 地址，格式為 127.0.0.1
     * @return 地區id
     */
    @SneakyThrows
    public static Integer getAreaId(String ip) {
        return Integer.parseInt(SEARCHER.search(ip.trim()));
    }

    /**
     * 查詢 IP 對應的地區編號
     *
     * @param ip IP 地址的時間戳，格式參考{@link Searcher#checkIP(String)} 的返回
     * @return 地區編號
     */
    @SneakyThrows
    public static Integer getAreaId(long ip) {
        return Integer.parseInt(SEARCHER.search(ip));
    }

    /**
     * 查詢 IP 對應的地區
     *
     * @param ip IP 地址，格式為 127.0.0.1
     * @return 地區
     */
    public static Area getArea(String ip) {
        return AreaUtils.getArea(getAreaId(ip));
    }

    /**
     * 查詢 IP 對應的地區
     *
     * @param ip IP 地址的時間戳，格式參考{@link Searcher#checkIP(String)} 的返回
     * @return 地區
     */
    public static Area getArea(long ip) {
        return AreaUtils.getArea(getAreaId(ip));
    }
}
