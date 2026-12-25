package cn.iocoder.yudao.module.infra.service.file;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import jakarta.validation.constraints.NotEmpty;

import java.io.InputStream;
import java.util.List;

/**
 * 檔案 Service 介面
 *
 * @author 芋道原始碼
 */
public interface FileService {

    /**
     * 獲得檔案分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 檔案分頁
     */
    PageResult<FileDO> getFilePage(FilePageReqVO pageReqVO);

    /**
     * 儲存檔案，並返回檔案的訪問路徑
     *
     * @param content   檔案內容
     * @param name      檔案名稱，允許空
     * @param directory 目錄，允許空
     * @param type      檔案的 MIME 型別，允許空
     * @return 檔案路徑
     */
    String createFile(@NotEmpty(message = "檔案內容不能為空") byte[] content,
                      String name, String directory, String type);

    /**
     * 儲存檔案流，邊讀邊寫到檔案儲存器，並返回檔案的訪問路徑
     *
     * @param content   檔案流，由呼叫方關閉
     * @param size      檔案大小，單位：位元組
     * @param name      檔案名稱，允許空
     * @param directory 目錄，允許空
     * @param type      檔案的 MIME 型別，允許空；以實際檔案內容探測的型別為準
     * @return 檔案路徑
     */
    String createFile(InputStream content, long size, String name, String directory, String type);

    /**
     * 生成檔案預簽名地址資訊，用於上傳
     *
     * @param name      檔名
     * @param directory 目錄
     * @return 預簽名地址資訊
     */
    FilePresignedUrlRespVO presignPutUrl(@NotEmpty(message = "檔名不能為空") String name,
                                         String directory);
    /**
     * 生成檔案預簽名地址資訊，用於讀取
     *
     * @param url 完整的檔案訪問地址
     * @param expirationSeconds 訪問有效期，單位秒
     * @return 檔案預簽名地址
     */
    String presignGetUrl(String url, Integer expirationSeconds);

    /**
     * 批次生成檔案預簽名地址，用於讀取
     *
     * @param urls 完整的檔案訪問地址列表
     * @param expirationSeconds 訪問有效期，單位秒
     * @return 按輸入順序返回的檔案預簽名地址列表
     */
    List<String> presignGetUrlList(List<String> urls, Integer expirationSeconds);

    /**
     * 建立檔案
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createFile(FileCreateReqVO createReqVO);
    FileDO getFile(Long id);

    /**
     * 刪除檔案
     *
     * @param id 編號
     */
    void deleteFile(Long id) throws Exception;

    /**
     * 批次刪除檔案
     *
     * @param ids 編號列表
     */
    void deleteFileList(List<Long> ids) throws Exception;

    /**
     * 獲得檔案內容
     *
     * @param configId 配置編號
     * @param path     檔案路徑
     * @return 檔案內容
     */
    byte[] getFileContent(Long configId, String path) throws Exception;

    /**
     * 開啟檔案流，用於邊讀邊寫
     *
     * @param configId 配置編號
     * @param path     檔案路徑
     * @return 檔案流，由呼叫方關閉；檔案不存在時，部分客戶端返回 null
     */
    InputStream getFileStream(Long configId, String path) throws Exception;

    /**
     * 獲得檔案
     *
     * @param configId 配置編號
     * @param path     檔案路徑
     * @return 檔案
     */
    FileDO getFileByConfigIdAndPath(Long configId, String path);

}
