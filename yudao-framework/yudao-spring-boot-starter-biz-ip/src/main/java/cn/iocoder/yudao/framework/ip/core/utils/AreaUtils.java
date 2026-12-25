package cn.iocoder.yudao.framework.ip.core.utils;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.text.csv.CsvRow;
import cn.hutool.core.text.csv.CsvUtil;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.ip.core.Area;
import cn.iocoder.yudao.framework.ip.core.enums.AreaTypeEnum;
import lombok.NonNull;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.findFirst;

/**
 * 區域工具類
 *
 * @author 芋道原始碼
 */
@Slf4j
@UtilityClass
public class AreaUtils {

    /**
     * Area 記憶體快取，提升訪問速度
     */
    private static Map<Integer, Area> areas;

    static {
        init();
    }

    /**
     * 初始化
     */
    private static void init() {
        try {
            long now = System.currentTimeMillis();
            areas = new HashMap<>();
            areas.put(Area.ID_GLOBAL, new Area(Area.ID_GLOBAL, "全球", 0, null, new ArrayList<>()));
            // 從 csv 中載入資料
            List<CsvRow> rows = CsvUtil.getReader().read(ResourceUtil.getUtf8Reader("area.csv")).getRows();
            rows.remove(0); // 刪除 header
            for (CsvRow row : rows) {
                Area area = new Area(Integer.valueOf(row.get(0)), row.get(1), Integer.valueOf(row.get(2)), null, new ArrayList<>());
                areas.put(area.getId(), area);
            }

            // 構建父子關係：因為 Area 中沒有 parentId 欄位,所以需要重複讀取
            for (CsvRow row : rows) {
                Area area = areas.get(Integer.valueOf(row.get(0))); // 自己
                Area parent = areas.get(Integer.valueOf(row.get(3))); // 父
                Assert.isTrue(area != parent, "{}:父子節點相同", area.getName());
                area.setParent(parent);
                parent.getChildren().add(area);
            }
            log.info("啟動載入 AreaUtils 成功，耗時 ({}) 毫秒", System.currentTimeMillis() - now);
        } catch (Exception e) {
            throw new RuntimeException("AreaUtils 初始化失敗", e);
        }
    }

    /**
     * 獲得指定編號對應的區域
     *
     * @param id 區域編號
     * @return 區域
     */
    public static Area getArea(Integer id) {
        return areas.get(id);
    }

    /**
     * 獲得指定區域對應的編號
     *
     * @param pathStr 區域路徑，例如說：河南省/石家莊市/新華區
     * @return 區域
     */
    public static Area parseArea(String pathStr) {
        String[] paths = pathStr.split("/");
        Area area = null;
        for (String path : paths) {
            if (area == null) {
                area = findFirst(areas.values(), item -> item.getName().equals(path));
            } else {
                area = findFirst(area.getChildren(), item -> item.getName().equals(path));
            }
        }
        return area;
    }

    /**
     * 取得所有節點的全路徑名稱如：河南省/石家莊市/新華區
     *
     * @param areas 地區樹
     * @return 所有節點的全路徑名稱
     */
    public static List<String> getAreaNodePathList(List<Area> areas) {
        List<String> paths = new ArrayList<>();
        areas.forEach(area -> getAreaNodePathList(area, "", paths));
        return paths;
    }

    /**
     * 構建一棵樹的所有節點的全路徑名稱，並將其儲存為 "祖先/父級/子級" 的形式
     *
     * @param node  父節點
     * @param path  全路徑名稱
     * @param paths 全路徑名稱列表，省份/城市/地區
     */
    private static void getAreaNodePathList(Area node, String path, List<String> paths) {
        if (node == null) {
            return;
        }
        // 構建目前節點的路徑
        String currentPath = path.isEmpty() ? node.getName() : path + "/" + node.getName();
        paths.add(currentPath);
        // 遞迴遍歷子節點
        for (Area child : node.getChildren()) {
            getAreaNodePathList(child, currentPath, paths);
        }
    }

    /**
     * 格式化區域
     *
     * @param id 區域編號
     * @return 格式化後的區域
     */
    public static String format(Integer id) {
        return format(id, " ");
    }

    /**
     * 格式化區域
     *
     * 例如說：
     * 1. id = “靜安區”時：上海 上海市 靜安區
     * 2. id = “上海市”時：上海 上海市
     * 3. id = “上海”時：上海
     * 4. id = “美國”時：美國
     * 當區域在中國時，預設不顯示中國
     *
     * @param id        區域編號
     * @param separator 分隔符
     * @return 格式化後的區域
     */
    public static String format(Integer id, String separator) {
        // 獲得區域
        Area area = areas.get(id);
        if (area == null) {
            return null;
        }

        // 格式化
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < AreaTypeEnum.values().length; i++) { // 避免死迴圈
            sb.insert(0, area.getName());
            // “遞迴”父節點
            area = area.getParent();
            if (area == null
                    || ObjectUtils.equalsAny(area.getId(), Area.ID_GLOBAL, Area.ID_CHINA)) { // 跳過父節點為中國的情況
                break;
            }
            sb.insert(0, separator);
        }
        return sb.toString();
    }

    /**
     * 取得指定型別的區域列表
     *
     * @param type 區域型別
     * @param func 轉換函式
     * @param <T>  結果型別
     * @return 區域列表
     */
    public static <T> List<T> getByType(AreaTypeEnum type, Function<Area, T> func) {
        return convertList(areas.values(), func, area -> type.getType().equals(area.getType()));
    }

    /**
     * 根據區域編號、上級區域型別，取得上級區域編號
     *
     * @param id   區域編號
     * @param type 區域型別
     * @return 上級區域編號
     */
    public static Integer getParentIdByType(Integer id, @NonNull AreaTypeEnum type) {
        for (int i = 0; i < Byte.MAX_VALUE; i++) {
            Area area = AreaUtils.getArea(id);
            if (area == null) {
                return null;
            }
            // 情況一：匹配到，返回它
            if (type.getType().equals(area.getType())) {
                return area.getId();
            }
            // 情況二：找到根節點，返回空
            if (area.getParent() == null || area.getParent().getId() == null) {
                return null;
            }
            // 其它：繼續向上查詢
            id = area.getParent().getId();
        }
        return null;
    }

}
