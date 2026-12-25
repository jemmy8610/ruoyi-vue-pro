package cn.iocoder.yudao.framework.common.util.io;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import lombok.SneakyThrows;

import java.io.File;

/**
 * 檔案工具類
 *
 * @author 芋道原始碼
 */
public class FileUtils {

    /**
     * 建立臨時檔案
     * 該檔案會在 JVM 退出時，進行刪除
     *
     * @param data 檔案內容
     * @return 檔案
     */
    @SneakyThrows
    public static File createTempFile(String data) {
        File file = createTempFile();
        // 寫入內容
        FileUtil.writeUtf8String(data, file);
        return file;
    }

    /**
     * 建立臨時檔案
     * 該檔案會在 JVM 退出時，進行刪除
     *
     * @param data 檔案內容
     * @return 檔案
     */
    @SneakyThrows
    public static File createTempFile(byte[] data) {
        File file = createTempFile();
        // 寫入內容
        FileUtil.writeBytes(data, file);
        return file;
    }

    /**
     * 建立臨時檔案，無內容
     * 該檔案會在 JVM 退出時，進行刪除
     *
     * @return 檔案
     */
    @SneakyThrows
    public static File createTempFile() {
        // 建立檔案，透過 UUID 保證唯一
        File file = File.createTempFile(IdUtil.simpleUUID(), null);
        // 標記 JVM 退出時，自動刪除
        file.deleteOnExit();
        return file;
    }

}
