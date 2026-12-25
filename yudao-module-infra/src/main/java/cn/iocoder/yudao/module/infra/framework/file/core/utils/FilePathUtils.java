package cn.iocoder.yudao.module.infra.framework.file.core.utils;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;

import java.nio.file.InvalidPathException;
import java.nio.file.Paths;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.FILE_PATH_INVALID;

/**
 * 檔案路徑工具類
 *
 * @author 芋道原始碼
 */
public class FilePathUtils {

    private FilePathUtils() {
    }

    /**
     * 驗證檔名是否合法，禁止攜帶目錄路徑。
     *
     * @param name 檔名
     * @return 檔名
     */
    public static String validateFileName(String name) {
        if (StrUtil.isEmpty(name)) {
            return name;
        }
        if (!isPathValid(name) || StrUtil.contains(name, StrUtil.SLASH) || !StrUtil.equals(name, FileUtil.getName(name))) {
            throw exception(FILE_PATH_INVALID);
        }
        return name;
    }

    /**
     * 驗證檔案目錄是否合法。
     *
     * @param directory 檔案目錄，允許為空
     * @return 是否合法
     */
    public static boolean isDirectoryValid(String directory) {
        return StrUtil.isEmpty(directory) || isPathValid(directory);
    }

    /**
     * 驗證檔案目錄是否合法，不合法時丟擲業務異常。
     *
     * @param directory 檔案目錄，允許為空
     */
    public static void validateDirectory(String directory) {
        if (!isDirectoryValid(directory)) {
            throw exception(FILE_PATH_INVALID);
        }
    }

    /**
     * 驗證檔案相對路徑是否合法，不合法時丟擲業務異常。
     *
     * @param path 檔案相對路徑
     */
    public static void validatePath(String path) {
        if (StrUtil.isEmpty(path) || !isPathValid(path)) {
            throw exception(FILE_PATH_INVALID);
        }
    }

    /**
     * 驗證路徑是否為安全的相對路徑，禁止絕對路徑、Windows 磁碟機代號、反斜槓、空路徑段和目錄穿越。
     *
     * @param path 路徑
     * @return 是否合法
     */
    private static boolean isPathValid(String path) {
        // 不能以 / 或 \ 開頭，避免傳入絕對路徑
        if (StrUtil.startWithAny(path, StrUtil.SLASH, "\\")) {
            return false;
        }
        // 不能包含反斜槓或空字元，避免繞過不同系統的路徑解析
        if (StrUtil.contains(path, "\\") || path.indexOf('\0') >= 0) {
            return false;
        }
        // 不能是 Windows 磁碟機代號路徑，例如 C:/test.jpg
        if (path.length() >= 2 && Character.isLetter(path.charAt(0)) && path.charAt(1) == ':') {
            return false;
        }
        try {
            // 使用 JDK Path 再兜底判斷一次絕對路徑
            if (Paths.get(path).isAbsolute()) {
                return false;
            }
        } catch (InvalidPathException ex) {
            return false;
        }
        // 不能包含空路徑段、目前目錄或上級目錄，避免目錄穿越
        for (String segment : path.split(StrUtil.SLASH, -1)) {
            if (StrUtil.isEmpty(segment) || StrUtil.equalsAny(segment, ".", "..")) {
                return false;
            }
        }
        return true;
    }

}
