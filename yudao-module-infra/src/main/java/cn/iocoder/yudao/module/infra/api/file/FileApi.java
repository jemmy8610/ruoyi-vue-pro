package cn.iocoder.yudao.module.infra.api.file;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 檔案 API 介面
 *
 * @author 芋道原始碼
 */
public interface FileApi {

    /**
     * 儲存檔案，並返回檔案的訪問路徑
     *
     * @param content 檔案內容
     * @return 檔案路徑
     */
    default String createFile(byte[] content) {
        return createFile(content, null, null, null);
    }

    /**
     * 儲存檔案，並返回檔案的訪問路徑
     *
     * @param content 檔案內容
     * @param name 檔案名稱，允許空
     * @return 檔案路徑
     */
    default String createFile(byte[] content, String name) {
        return createFile(content, name, null, null);
    }

    /**
     * 儲存檔案，並返回檔案的訪問路徑
     *
     * @param content 檔案內容
     * @param name 檔案名稱，允許空
     * @param directory 目錄，允許空
     * @param type 檔案的 MIME 型別，允許空
     * @return 檔案路徑
     */
    String createFile(@NotEmpty(message = "檔案內容不能為空") byte[] content,
                      String name, String directory, String type);

    /**
     * 生成檔案預簽名地址，用於讀取
     *
     * @param url 完整的檔案訪問地址
     * @param expirationSeconds 訪問有效期，單位秒
     * @return 檔案預簽名地址
     */
    String presignGetUrl(@NotEmpty(message = "URL 不能為空") String url,
                         Integer expirationSeconds);

    /**
     * 批次生成檔案預簽名地址，用於讀取
     *
     * @param urls 完整的檔案訪問地址列表
     * @param expirationSeconds 訪問有效期，單位秒
     * @return 按輸入順序返回的檔案預簽名地址列表
     */
    List<String> presignGetUrlList(
            @NotNull(message = "URL 列表不能為空") List<@NotEmpty(message = "URL 不能為空") String> urls,
            Integer expirationSeconds);

    /**
     * 生成檔案預簽名地址，用於讀取
     *
     * 不支援預簽名的儲存（例如本地、資料庫），直接返回原地址；其它異常繼續丟擲
     *
     * @param url 完整的檔案訪問地址
     * @return 檔案預簽名地址
     */
    default String presignGetUrlQuietly(String url) {
        try {
            return presignGetUrl(url, null);
        } catch (UnsupportedOperationException e) {
            return url;
        }
    }

}
