package cn.iocoder.yudao;

import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.collection.SetUtils;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static java.io.File.separator;

/**
 * 專案修改器，一鍵替換 Maven 的 groupId、artifactId，專案的 package 等
 * <p>
 * 透過修改 groupIdNew、artifactIdNew、projectBaseDirNew 三個變數
 *
 * @author 芋道原始碼
 */
@Slf4j
public class ProjectReactor {

    private static final String GROUP_ID = "cn.iocoder.boot";
    private static final String ARTIFACT_ID = "yudao";
    private static final String PACKAGE_NAME = "cn.iocoder.yudao";
    private static final String TITLE = "芋道管理系統";

    /**
     * 白名單檔案，不進行重寫，避免出問題
     */
    private static final Set<String> WHITE_FILE_TYPES = SetUtils.asSet("gif", "jpg", "svg", "png", // 圖片
            "eot", "woff2", "ttf", "woff",  // 字型
            "xdb"); // IP 庫

    /**
     * POM 中不進行重寫的內容：芋道 Milo 是釋出到 Maven 倉庫的外部製品，改寫座標後將無法下載
     *
     * 1. cn.iocoder.boot:yudao-milo[-jdk8]-{bom,sdk-client,sdk-server} 座標：同一元素的直接子元素 groupId、artifactId
     * 2. yudao-milo.version 屬性的宣告及其引用
     */
    private static final Set<String> POM_KEEP_MILO_ARTIFACT_IDS = SetUtils.asSet(
            "yudao-milo-bom", "yudao-milo-sdk-client", "yudao-milo-sdk-server",
            "yudao-milo-jdk8-bom", "yudao-milo-jdk8-sdk-client", "yudao-milo-jdk8-sdk-server");
    private static final Pattern POM_KEEP_MILO_VERSION = Pattern.compile("</?yudao-milo\\.version\\s*>|\\$\\{yudao-milo\\.version}");
    private static final Pattern POM_COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern POM_TAG = Pattern.compile("<(/?)([\\w.-]+)[^>]*?(/?)>"); // 1：結束標籤；2：標籤名；3：自閉合
    private static final String POM_KEEP_PLACEHOLDER = "__PROJECT_REACTOR_KEEP_%d__";

    public static void main(String[] args) {
        long start = System.currentTimeMillis();
        String projectBaseDir = getProjectBaseDir();
        log.info("[main][原專案路勁改地址 ({})]", projectBaseDir);

        // ========== 配置，需要你手動修改 ==========
        String groupIdNew = "cn.star.gg";
        String artifactIdNew = "star";
        String packageNameNew = "cn.start.pp";
        String titleNew = "土豆管理系統";
        String projectBaseDirNew = projectBaseDir + "-new"; // 一鍵改名後，“新”專案所在的目錄
        log.info("[main][檢測新專案目錄 ({})是否存在]", projectBaseDirNew);
        if (FileUtil.exist(projectBaseDirNew)) {
            log.error("[main][新專案目錄檢測 ({})已存在，請更改新的目錄！程式退出]", projectBaseDirNew);
            return;
        }
        // 如果新目錄中存在 PACKAGE_NAME，ARTIFACT_ID 等關鍵字，路徑會被替換，導致生成的檔案不在預期目錄
        if (StrUtil.containsAny(projectBaseDirNew, PACKAGE_NAME, ARTIFACT_ID, StrUtil.upperFirst(ARTIFACT_ID))) {
            log.error("[main][新專案目錄 `projectBaseDirNew` 檢測 ({}) 存在衝突名稱「{}」或者「{}」，請更改新的目錄！程式退出]",
                    projectBaseDirNew, PACKAGE_NAME, ARTIFACT_ID);
            return;
        }
        log.info("[main][完成新專案目錄檢測，新專案路徑地址 ({})]", projectBaseDirNew);
        // 獲得需要複製的檔案
        log.info("[main][開始獲得需要重寫的檔案，預計需要 10-20 秒]");
        Collection<File> files = listFiles(projectBaseDir);
        log.info("[main][需要重寫的檔案數量：{}，預計需要 15-30 秒]", files.size());
        // 寫入檔案
        files.forEach(file -> {
            // 如果是白名單的檔案型別，不進行重寫，直接複製
            String fileType = getFileType(file);
            if (WHITE_FILE_TYPES.contains(fileType)) {
                copyFile(file, projectBaseDir, projectBaseDirNew, packageNameNew, artifactIdNew);
                return;
            }
            // 如果非白名單的檔案型別，重寫內容，在生成檔案
            String content = replaceFileContent(file, groupIdNew, artifactIdNew, packageNameNew, titleNew);
            writeFile(file, content, projectBaseDir, projectBaseDirNew, packageNameNew, artifactIdNew);
        });
        log.info("[main][重寫完成]共耗時：{} 秒", (System.currentTimeMillis() - start) / 1000);
    }

    private static String getProjectBaseDir() {
        String baseDir = System.getProperty("user.dir");
        if (StrUtil.isEmpty(baseDir)) {
            throw new NullPointerException("專案基礎路徑不存在");
        }
        return baseDir;
    }

    private static Collection<File> listFiles(String projectBaseDir) {
        Collection<File> files = FileUtil.loopFiles(projectBaseDir);
        // 移除 IDEA、Git 自身的檔案、Node 編譯出來的檔案
        files = files.stream()
                .filter(file -> !file.getPath().contains(separator + "target" + separator)
                        && !file.getPath().contains(separator + "node_modules" + separator)
                        && !file.getPath().contains(separator + ".idea" + separator)
                        && !file.getPath().contains(separator + ".git" + separator)
                        && !file.getPath().contains(separator + "dist" + separator)
                        && !file.getPath().contains(".iml")
                        && !file.getPath().contains(".html.gz"))
                .collect(Collectors.toList());
        return files;
    }

    private static String replaceFileContent(File file, String groupIdNew,
                                             String artifactIdNew, String packageNameNew,
                                             String titleNew) {
        String content = FileUtil.readString(file, StandardCharsets.UTF_8);
        // 如果是白名單的檔案型別，不進行重寫
        String fileType = getFileType(file);
        if (WHITE_FILE_TYPES.contains(fileType)) {
            return content;
        }
        // 如果是 POM 檔案，先用佔位符保護不需要重寫的內容
        List<String> keeps = new ArrayList<>();
        if ("pom.xml".equals(file.getName())) {
            content = keepPomMiloCoordinates(content, keeps);
            content = keepPomContent(content, POM_KEEP_MILO_VERSION, keeps);
        }
        // 執行檔案內容都重寫
        content = content.replaceAll(GROUP_ID, groupIdNew)
                .replaceAll(PACKAGE_NAME, packageNameNew)
                .replaceAll(ARTIFACT_ID, artifactIdNew) // 必須放在最後替換，因為 ARTIFACT_ID 太短！
                .replaceAll(StrUtil.upperFirst(ARTIFACT_ID), StrUtil.upperFirst(artifactIdNew))
                .replaceAll(TITLE, titleNew);
        // 還原被保護的內容
        for (int i = 0; i < keeps.size(); i++) {
            content = content.replace(String.format(POM_KEEP_PLACEHOLDER, i), keeps.get(i));
        }
        return content;
    }

    private static String keepPomContent(String content, Pattern pattern, List<String> keeps) {
        Matcher matcher = pattern.matcher(content);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, String.format(POM_KEEP_PLACEHOLDER, keeps.size()));
            keeps.add(matcher.group());
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String keepPomMiloCoordinates(String content, List<String> keeps) {
        // 1. 註解替換為等長空白：位置不變，且註解中的標籤不參與識別
        char[] chars = content.toCharArray();
        Matcher commentMatcher = POM_COMMENT.matcher(content);
        while (commentMatcher.find()) {
            Arrays.fill(chars, commentMatcher.start(), commentMatcher.end(), ' ');
        }
        String xml = new String(chars);
        // 2. 按標籤層級，收集每個元素的直接子元素 groupId、artifactId 的位置：{ 開始, 值開始, 值結束, 結束 }
        Map<Integer, Map<String, int[]>> coordinates = new HashMap<>(); // key：父元素開始標籤的位置
        Deque<Integer> parents = new ArrayDeque<>();
        Matcher tagMatcher = POM_TAG.matcher(xml);
        while (tagMatcher.find()) {
            boolean endTag = !tagMatcher.group(1).isEmpty();
            String name = tagMatcher.group(2);
            if (!tagMatcher.group(3).isEmpty()) { // 自閉合元素：沒有值，也不影響層級
                continue;
            }
            if ("groupId".equals(name) || "artifactId".equals(name)) { // 葉子元素：記錄到父元素下，無需入棧
                if (parents.isEmpty()) {
                    continue;
                }
                Map<String, int[]> coordinate = coordinates.computeIfAbsent(parents.peek(), key -> new HashMap<>());
                if (!endTag) {
                    coordinate.put(name, new int[]{tagMatcher.start(), tagMatcher.end(), -1, -1});
                } else if (coordinate.containsKey(name)) {
                    coordinate.get(name)[2] = tagMatcher.start();
                    coordinate.get(name)[3] = tagMatcher.end();
                }
            } else if (!endTag) {
                parents.push(tagMatcher.start());
            } else if (!parents.isEmpty()) {
                parents.pop();
            }
        }
        // 3. 將 Milo 座標的 groupId、artifactId 元素替換為佔位符
        List<int[]> ranges = new ArrayList<>();
        for (Map<String, int[]> coordinate : coordinates.values()) {
            int[] groupId = coordinate.get("groupId");
            int[] artifactId = coordinate.get("artifactId");
            if (groupId != null && groupId[3] > 0 && artifactId != null && artifactId[3] > 0
                    && GROUP_ID.equals(xml.substring(groupId[1], groupId[2]).trim())
                    && POM_KEEP_MILO_ARTIFACT_IDS.contains(xml.substring(artifactId[1], artifactId[2]).trim())) {
                ranges.add(groupId);
                ranges.add(artifactId);
            }
        }
        ranges.sort(Comparator.comparingInt(range -> range[0]));
        StringBuilder result = new StringBuilder();
        int last = 0;
        for (int[] range : ranges) {
            result.append(content, last, range[0]).append(String.format(POM_KEEP_PLACEHOLDER, keeps.size()));
            keeps.add(content.substring(range[0], range[3]));
            last = range[3];
        }
        return result.append(content.substring(last)).toString();
    }

    private static void writeFile(File file, String fileContent, String projectBaseDir,
                                  String projectBaseDirNew, String packageNameNew, String artifactIdNew) {
        String newPath = buildNewFilePath(file, projectBaseDir, projectBaseDirNew, packageNameNew, artifactIdNew);
        FileUtil.writeUtf8String(fileContent, newPath);
    }

    private static void copyFile(File file, String projectBaseDir,
                                 String projectBaseDirNew, String packageNameNew, String artifactIdNew) {
        String newPath = buildNewFilePath(file, projectBaseDir, projectBaseDirNew, packageNameNew, artifactIdNew);
        FileUtil.copyFile(file, new File(newPath));
    }

    private static String buildNewFilePath(File file, String projectBaseDir,
                                           String projectBaseDirNew, String packageNameNew, String artifactIdNew) {
        return file.getPath().replace(projectBaseDir, projectBaseDirNew) // 新目錄
                .replace(PACKAGE_NAME.replaceAll("\\.", Matcher.quoteReplacement(separator)),
                        packageNameNew.replaceAll("\\.", Matcher.quoteReplacement(separator)))
                .replace(ARTIFACT_ID, artifactIdNew) //
                .replaceAll(StrUtil.upperFirst(ARTIFACT_ID), StrUtil.upperFirst(artifactIdNew));
    }

    private static String getFileType(File file) {
        return file.length() > 0 ? FileTypeUtil.getType(file) : "";
    }

}
