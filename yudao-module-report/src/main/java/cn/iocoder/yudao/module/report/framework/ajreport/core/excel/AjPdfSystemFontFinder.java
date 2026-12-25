package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 系統中文字型探測：未配置 {@code yudao.report.ajreport.excel.pdf-font-path} 時，按常見系統路徑找可用的中文字型檔案
 *
 * 做成介面，便於測試裡替換（例如模擬“找不到任何中文字型”）
 *
 * @author 芋道原始碼
 */
@FunctionalInterface
public interface AjPdfSystemFontFinder {

    /**
     * @return 候選字型檔案，按優先順序從高到低；找不到返回空列表
     */
    List<File> find();

    /**
     * @return 預設實現：macOS、Linux、Windows 的常見中文字型路徑
     */
    static AjPdfSystemFontFinder defaultFinder() {
        return Default.INSTANCE;
    }

    /**
     * 預設實現
     */
    final class Default implements AjPdfSystemFontFinder {

        /**
         * 單例
         */
        private static final Default INSTANCE = new Default();

        /**
         * macOS、Windows 的固定路徑，優先 TrueType（.ttf、.ttc）
         */
        private static final String[] FIXED_PATHS = {
                // macOS
                "/System/Library/Fonts/PingFang.ttc",
                "/System/Library/Fonts/Hiragino Sans GB.ttc",
                "/System/Library/Fonts/STHeiti Light.ttc",
                "/System/Library/Fonts/STHeiti Medium.ttc",
                "/System/Library/Fonts/Supplemental/Songti.ttc",
                "/System/Library/Fonts/Supplemental/Arial Unicode.ttf",
                "/Library/Fonts/Arial Unicode.ttf",
                "/Library/Fonts/Microsoft/Kaiti.ttf",
                // Windows
                "C:/Windows/Fonts/msyh.ttc",
                "C:/Windows/Fonts/simsun.ttc",
                "C:/Windows/Fonts/simhei.ttf",
        };
        /**
         * Linux 的字型目錄
         */
        private static final String[] LINUX_DIRS = {"/usr/share/fonts", "/usr/local/share/fonts", "/usr/lib/jvm"};
        /**
         * Linux 上按檔名（小寫，包含即可）匹配的中文字型，按優先順序
         */
        private static final String[] LINUX_NAMES = {
                // TrueType 輪廓，可以子集嵌入
                "wqy-microhei", "wqy-zenhei", "wenquanyi", "droidsansfallback", "notosanssc", "notoserifsc", "arplukai",
                "arplumingcn", "uming", "ukai", "simsun", "simhei", "msyh",
                // Noto Sans CJK、思源黑體多為 CFF 輪廓，載入器會跳過；排在最後，萬一系統裡裝的是 TrueType 版本
                "notosanscjk", "notoserifcjk", "sourcehansans", "sourcehanserif"};

        /**
         * 先按 macOS、Windows 的固定路徑找，再在 Linux 字型目錄裡按檔名匹配
         *
         * @return 候選字型檔案，固定路徑在前，Linux 字型按 {@link #LINUX_NAMES} 的優先順序排序
         */
        @Override
        public List<File> find() {
            // 1. 固定路徑：存在即加入
            List<File> result = new ArrayList<>();
            for (String path : FIXED_PATHS) {
                File file = Paths.get(path).toFile();
                if (file.isFile()) {
                    result.add(file);
                }
            }
            // 2. Linux 字型目錄：最多向下 6 層，只收檔名能匹配上中文字型名的
            List<File> linuxFonts = new ArrayList<>();
            for (String dir : LINUX_DIRS) {
                Path root = Paths.get(dir);
                if (!Files.isDirectory(root)) {
                    continue;
                }
                try (Stream<Path> stream = Files.walk(root, 6)) {
                    linuxFonts.addAll(stream.filter(Files::isRegularFile)
                            .filter(p -> isFontFile(p.getFileName().toString().toLowerCase()))
                            .filter(p -> priority(p.getFileName().toString().toLowerCase()) >= 0)
                            .map(Path::toFile).collect(Collectors.toList()));
                } catch (IOException | RuntimeException ignored) { // 目錄不可讀，跳過
                }
            }
            // 3. 按名稱優先順序排序；同優先順序裡 TrueType（.ttc、.ttf）排在 CFF 的 .otf 前面
            linuxFonts.sort(Comparator.comparingInt((File f) -> priority(f.getName().toLowerCase()))
                    .thenComparingInt(f -> f.getName().toLowerCase().endsWith(".otf") ? 1 : 0)
                    .thenComparing(File::getPath));
            result.addAll(linuxFonts);
            return result;
        }

        private static boolean isFontFile(String name) {
            return name.endsWith(".ttc") || name.endsWith(".ttf") || name.endsWith(".otf");
        }

        private static int priority(String lowerName) {
            for (int i = 0; i < LINUX_NAMES.length; i++) {
                if (lowerName.contains(LINUX_NAMES[i])) {
                    return i;
                }
            }
            return -1;
        }

    }

}
