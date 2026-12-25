package cn.iocoder.yudao.module.infra.framework.file.core.client;

import java.io.InputStream;

/**
 * 檔案客戶端
 *
 * @author 芋道原始碼
 */
public interface FileClient {

    /**
     * 獲得客戶端編號
     *
     * @return 客戶端編號
     */
    Long getId();

    /**
     * 上傳檔案
     *
     * @param content 檔案流
     * @param path    相對路徑
     * @return 完整路徑，即 HTTP 訪問地址
     * @throws Exception 上傳檔案時，丟擲 Exception 異常
     */
    String upload(byte[] content, String path, String type) throws Exception;

    /**
     * 上傳檔案流，邊讀邊寫到檔案儲存器
     *
     * @param content 檔案流，由呼叫方關閉
     * @param size    檔案大小，單位：位元組
     * @param path    相對路徑
     * @param type    檔案的 MIME 型別
     * @return 完整路徑，即 HTTP 訪問地址
     * @throws Exception 上傳檔案時，丟擲 Exception 異常
     */
    String upload(InputStream content, long size, String path, String type) throws Exception;

    /**
     * 刪除檔案
     *
     * @param path 相對路徑
     * @throws Exception 刪除檔案時，丟擲 Exception 異常
     */
    void delete(String path) throws Exception;

    /**
     * 獲得檔案的內容
     *
     * @param path 相對路徑
     * @return 檔案的內容
     */
    byte[] getContent(String path) throws Exception;

    /**
     * 開啟檔案流，用於邊讀邊寫
     *
     * @param path 相對路徑
     * @return 檔案流，由呼叫方關閉；檔案不存在時，部分客戶端返回 null
     */
    InputStream getStream(String path) throws Exception;

    // ========== 檔案簽名，目前僅 S3 支援 ==========

    /**
     * 獲得檔案預簽名地址，用於上傳
     *
     * @param path 相對路徑
     * @return 檔案預簽名地址
     */
    default String presignPutUrl(String path) {
        throw new UnsupportedOperationException("不支援的操作");
    }

    /**
     * 生成檔案預簽名地址，用於讀取
     *
     * @param url 完整的檔案訪問地址
     * @param expirationSeconds 訪問有效期，單位秒
     * @return 檔案預簽名地址
     */
    default String presignGetUrl(String url, Integer expirationSeconds) {
        throw new UnsupportedOperationException("不支援的操作");
    }

}
