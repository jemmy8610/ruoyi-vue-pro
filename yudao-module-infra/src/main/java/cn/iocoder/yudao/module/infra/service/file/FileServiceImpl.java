package cn.iocoder.yudao.module.infra.service.file;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileMapper;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClient;
import cn.iocoder.yudao.module.infra.framework.file.core.utils.FilePathUtils;
import cn.iocoder.yudao.module.infra.framework.file.core.utils.FileTypeUtils;
import com.google.common.annotations.VisibleForTesting;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import org.apache.tika.mime.MimeTypes;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static cn.hutool.core.date.DatePattern.PURE_DATE_PATTERN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.*;

/**
 * 檔案 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
public class FileServiceImpl implements FileService {

    /**
     * 允許上傳的檔案型別，可按業務需要調整
     */
    private static final Set<String> ALLOWED_FILE_TYPES = Collections.unmodifiableSet(CollUtil.newHashSet(
            // 圖片
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp",
            "image/vnd.microsoft.icon", "image/tiff", "image/avif", "image/heic", "image/heif", "image/svg+xml",
            // 文件
            "application/pdf", "text/plain", "text/csv", "text/markdown", "text/html", "application/xhtml+xml",
            "application/xml", "application/json", "application/epub+zip", "message/rfc822", "application/vnd.ms-outlook",
            "application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            // 壓縮包
            "application/zip", "application/x-rar-compressed", "application/x-7z-compressed", "application/gzip",
            // 音影片
            "audio/mpeg", "audio/vnd.wave", "audio/vorbis", "audio/ogg", "audio/opus", "audio/mp4", "audio/webm",
            "audio/x-aac", "audio/x-flac", "audio/amr", "audio/x-ms-wma",
            "video/mp4", "video/quicktime", "video/x-msvideo", "video/webm", "video/x-ms-wmv", "video/x-flv",
            "application/x-matroska", "video/x-matroska"
    ));

    /**
     * 允許上傳的二進位制檔案字尾，例如說 IoT OTA 韌體的 .bin
     *
     * 為什麼不直接放行 application/octet-stream？它也是所有未知字尾、未知內容的識別結果，放行後等於不限制型別。
     * 所以只放行這裡的字尾，並且上傳內容也必須識別為 application/octet-stream（不能是可執行檔案、指令碼、HTML 等）
     */
    private static final Set<String> ALLOWED_BINARY_EXTENSIONS = Collections.singleton("bin");

    /**
     * 上傳檔案的字首，是否包含日期（yyyyMMdd）
     *
     * 目的：按照日期，進行分目錄
     */
    static boolean PATH_PREFIX_DATE_ENABLE = true;
    /**
     * 上傳檔案的字尾，是否啟用
     *
     * 演算法：目前時間戳（毫秒）+ 5 位隨機數；目的是保證檔案的唯一性，避免覆蓋
     * 定製：可按需調整成 UUID、或者其他方式
     */
    static boolean PATH_SUFFIX_TIMESTAMP_ENABLE = false;
    /**
     * 字尾是否作為上級目錄
     *
     * true：{@code yyyyMMdd/<字尾>/原檔名.ext}；保留原檔名
     * false：{@code yyyyMMdd/原檔名_<字尾>.ext}；字尾拼到檔名
     */
    static boolean PATH_SUFFIX_AS_DIRECTORY = true;

    @Resource
    private FileConfigService fileConfigService;

    @Resource
    private FileMapper fileMapper;

    @Override
    public PageResult<FileDO> getFilePage(FilePageReqVO pageReqVO) {
        return fileMapper.selectPage(pageReqVO);
    }

    @Override
    @SneakyThrows
    public String createFile(byte[] content, String name, String directory, String type) {
        // 1.1 處理 name 的合法性，禁止攜帶目錄路徑
        name = FilePathUtils.validateFileName(name);

        // 1.2.1 驗證檔案內容和型別，不信任客戶端傳入的 type
        if (ArrayUtil.isEmpty(content)) {
            throw exception(FILE_IS_EMPTY);
        }
        type = FileTypeUtils.getMineType(content, name);
        validateContentType(type, name);
        // 1.2.2 處理 name 為空的情況
        if (StrUtil.isEmpty(name)) {
            name = DigestUtil.sha256Hex(content);
        }
        name = appendExtension(name, type);

        // 2.1 生成上傳的 path，需要保證唯一
        String path = generateUploadPath(name, directory);
        // 2.2 上傳到檔案儲存器
        FileClient client = fileConfigService.getMasterFileClient();
        Assert.notNull(client, "客戶端(master) 不能為空");
        String url = client.upload(content, path, type);

        // 3. 儲存到資料庫
        fileMapper.insert(new FileDO().setConfigId(client.getId())
                .setName(name).setPath(path).setUrl(url)
                .setType(type).setSize((long) content.length));
        return url;
    }

    @Override
    @SneakyThrows
    public String createFile(InputStream content, long size, String name, String directory, String type) {
        // 1.1 處理 name 的合法性，禁止攜帶目錄路徑
        name = FilePathUtils.validateFileName(name);
        if (size <= 0) {
            throw exception(FILE_IS_EMPTY);
        }
        File tempFile = null;
        try {
            // 1.2 name 為空時按內容摘要命名：先邊讀邊寫到臨時檔案計算摘要，再從臨時檔案上傳，不把整個檔案讀入記憶體
            if (StrUtil.isEmpty(name)) {
                tempFile = FileUtil.createTempFile();
                FileUtil.writeFromStream(content, tempFile, false);
                name = DigestUtil.sha256Hex(tempFile);
                size = tempFile.length();
            }
            try (InputStream tempInput = tempFile != null ? FileUtil.getInputStream(tempFile) : null) {
                // 支援 mark / reset，型別探測只讀取檔案頭部，讀取後重設，上傳時不丟失頭部內容
                InputStream input = new BufferedInputStream(tempInput != null ? tempInput : content);
                return doCreateFile(input, size, name, directory);
            }
        } finally {
            FileUtil.del(tempFile);
        }
    }

    /**
     * 上傳檔案到 master 儲存器，並儲存檔案記錄
     *
     * content 必須支援 mark / reset。探測型別時只讀取頭部，讀取後重設，上傳時不丟失內容。
     * 檔案型別按實際內容識別，不信任客戶端傳入的型別。上傳成功後才寫資料庫。
     *
     * @param content   檔案內容
     * @param size      檔案大小
     * @param name      原檔名
     * @param directory 目錄，允許空
     * @return 檔案訪問地址
     */
    private String doCreateFile(InputStream content, long size, String name, String directory) throws Exception {
        // 1.1 驗證檔案內容非空和實際型別，不信任客戶端傳入的 type
        content.mark(1);
        if (content.read() < 0) {
            throw exception(FILE_IS_EMPTY);
        }
        content.reset();
        String type = FileTypeUtils.getMineType(content, name);
        validateContentType(type, name);
        // 1.2 如果 name 沒有字尾，則按型別補充字尾
        name = appendExtension(name, type);

        // 2.1 生成上傳的 path，需要保證唯一
        String path = generateUploadPath(name, directory);
        // 2.2 邊讀邊寫到檔案儲存器
        FileClient client = fileConfigService.getMasterFileClient();
        Assert.notNull(client, "客戶端(master) 不能為空");
        String url = client.upload(content, size, path, type);

        // 3. 儲存到資料庫
        fileMapper.insert(new FileDO().setConfigId(client.getId())
                .setName(name).setPath(path).setUrl(url)
                .setType(type).setSize(size));
        return url;
    }

    /**
     * 驗證檔案的實際型別：必須在允許上傳的型別內，且圖片、二進位制檔案的字尾與實際型別一致
     *
     * @param type 檔案內容探測的型別
     * @param name 檔名
     */
    private void validateContentType(String type, String name) {
        String nameType = StrUtil.isNotEmpty(FileUtil.extName(name)) ? validateFileType(name) : null;
        if (!isAllowedFileType(type, name)
                // 圖片、二進位制檔案（例如說 .bin 韌體）：內容識別的型別，必須與字尾一致
                || ((FileTypeUtils.isImage(nameType) || isAllowedBinaryFile(nameType, name))
                    && ObjUtil.notEqual(type, nameType))) {
            throw exception(FILE_TYPE_NOT_ALLOWED);
        }
    }

    /**
     * 如果 name 沒有字尾，則按檔案型別補充字尾
     *
     * @param name 檔名
     * @param type 檔案型別
     * @return 檔名
     */
    private static String appendExtension(String name, String type) {
        if (StrUtil.isNotEmpty(FileUtil.extName(name))) {
            return name;
        }
        String extension = FileTypeUtils.getExtension(type);
        return StrUtil.isNotEmpty(extension) ? name + extension : name;
    }

    @VisibleForTesting
    String generateUploadPath(String name, String directory) {
        // 1.1 處理 name 和 directory 的合法性
        name = FilePathUtils.validateFileName(name);
        FilePathUtils.validatePath(name);
        FilePathUtils.validateDirectory(directory);
        // 1.2 生成字首、字尾
        String prefix = null;
        if (PATH_PREFIX_DATE_ENABLE) {
            prefix = LocalDateTimeUtil.format(LocalDateTimeUtil.now(), PURE_DATE_PATTERN);
        }
        String suffix = null;
        if (PATH_SUFFIX_TIMESTAMP_ENABLE) {
            // 5 位隨機數，避免同一毫秒內的重複
            suffix = String.valueOf(System.currentTimeMillis()) + RandomUtil.randomInt(10000, 100000);
        }

        // 2.1 先拼接 suffix 字尾
        if (StrUtil.isNotEmpty(suffix)) {
            if (PATH_SUFFIX_AS_DIRECTORY) {
                name = suffix + StrUtil.SLASH + name;
            } else {
                String ext = FileUtil.extName(name);
                if (StrUtil.isNotEmpty(ext)) {
                    name = FileUtil.mainName(name) + StrUtil.C_UNDERLINE + suffix + StrUtil.DOT + ext;
                } else {
                    name = name + StrUtil.C_UNDERLINE + suffix;
                }
            }
        }
        // 2.2 再拼接 prefix 字首
        if (StrUtil.isNotEmpty(prefix)) {
            name = prefix + StrUtil.SLASH + name;
        }
        // 2.3 最後拼接 directory 目錄
        if (StrUtil.isNotEmpty(directory)) {
            name = directory + StrUtil.SLASH + name;
        }
        return name;
    }

    @Override
    @SneakyThrows
    public FilePresignedUrlRespVO presignPutUrl(String name, String directory) {
        // 1.1 生成上傳的 path，需要保證唯一
        String path = generateUploadPath(name, directory);
        // 1.2 前端直傳無法讀取檔案內容，此處僅驗證檔名型別
        validateFileType(name);

        // 2. 取得檔案預簽名地址
        FileClient fileClient = fileConfigService.getMasterFileClient();
        String uploadUrl = fileClient.presignPutUrl(path);
        String visitUrl = fileClient.presignGetUrl(path, null);
        return new FilePresignedUrlRespVO().setConfigId(fileClient.getId())
                .setPath(path).setUploadUrl(uploadUrl).setUrl(visitUrl);
    }

    @Override
    public String presignGetUrl(String url, Integer expirationSeconds) {
        FileClient fileClient = fileConfigService.getMasterFileClient();
        return fileClient.presignGetUrl(url, expirationSeconds);
    }

    @Override
    public List<String> presignGetUrlList(List<String> urls, Integer expirationSeconds) {
        if (CollUtil.isEmpty(urls)) {
            return Collections.emptyList();
        }
        FileClient fileClient = fileConfigService.getMasterFileClient();
        return convertList(urls, url -> fileClient.presignGetUrl(url, expirationSeconds));
    }

    @Override
    public Long createFile(FileCreateReqVO createReqVO) {
        // 1.1 驗證引數的合法性
        FilePathUtils.validatePath(createReqVO.getPath());
        createReqVO.setName(FilePathUtils.validateFileName(createReqVO.getName()));
        // 1.2 驗證原檔名和儲存路徑的型別，前端直傳不驗證檔案內容
        String type = validateFileType(createReqVO.getName());
        if (ObjUtil.notEqual(type, validateFileType(FileUtil.getName(createReqVO.getPath())))) {
            throw exception(FILE_TYPE_NOT_ALLOWED);
        }
        createReqVO.setType(type);
        // 1.3 處理 URL 的合法性，移除 URL 中的查詢引數（例如簽名引數），保證 URL 的唯一性
        createReqVO.setUrl(HttpUtils.removeUrlQuery(createReqVO.getUrl())); // 目的：移除私有桶情況下，URL 的簽名引數

        // 2. 儲存到資料庫
        FileDO file = BeanUtils.toBean(createReqVO, FileDO.class);
        fileMapper.insert(file);
        return file.getId();
    }

    /**
     * 按檔名字尾獲得型別，並驗證它允許上傳
     *
     * 不允許時丟擲 FILE_TYPE_NOT_ALLOWED。
     *
     * @param name 檔名
     * @return 檔案型別
     */
    private String validateFileType(String name) {
        String type = FileTypeUtils.getMineType(name);
        if (!isAllowedFileType(type, name)) {
            throw exception(FILE_TYPE_NOT_ALLOWED);
        }
        return type;
    }

    private static boolean isAllowedFileType(String type, String name) {
        return ALLOWED_FILE_TYPES.contains(type) || isAllowedBinaryFile(type, name);
    }

    /**
     * 判斷是否是允許上傳的二進位制檔案，例如說 .bin 韌體
     *
     * 只有型別識別為 application/octet-stream 時，才按字尾白名單放行。字尾不區分大小寫。
     *
     * @param type 檔案型別
     * @param name 檔名
     * @return 是否允許
     */
    private static boolean isAllowedBinaryFile(String type, String name) {
        if (ObjUtil.notEqual(type, MimeTypes.OCTET_STREAM)) {
            return false;
        }
        String extension = FileUtil.extName(name);
        return StrUtil.isNotEmpty(extension) && ALLOWED_BINARY_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    @Override
    public FileDO getFile(Long id) {
        return validateFileExists(id);
    }

    @Override
    public void deleteFile(Long id) throws Exception {
        // 1.1 驗證存在
        FileDO file = validateFileExists(id);
        // 1.2 驗證路徑合法性，避免誤刪檔案儲存器中的其他檔案
        FilePathUtils.validatePath(file.getPath());

        // 2.1 從檔案儲存器中刪除
        FileClient client = fileConfigService.getFileClient(file.getConfigId());
        Assert.notNull(client, "客戶端({}) 不能為空", file.getConfigId());
        client.delete(file.getPath());

        // 2.2 刪除記錄
        fileMapper.deleteById(id);
    }

    @Override
    @SneakyThrows
    public void deleteFileList(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // 1. 先驗證全部檔案的路徑和客戶端，避免刪除了部分檔案儲存器中的檔案後才失敗
        List<FileDO> files = fileMapper.selectByIds(ids);
        List<FileClient> clients = new ArrayList<>(files.size());
        for (FileDO file : files) {
            FilePathUtils.validatePath(file.getPath());
            FileClient client = fileConfigService.getFileClient(file.getConfigId());
            Assert.notNull(client, "客戶端({}) 不能為空", file.getConfigId());
            clients.add(client);
        }

        // 2.1 從檔案儲存器中刪除
        for (int i = 0; i < files.size(); i++) {
            clients.get(i).delete(files.get(i).getPath());
        }

        // 2.2 刪除記錄
        fileMapper.deleteByIds(ids);
    }

    private FileDO validateFileExists(Long id) {
        FileDO fileDO = fileMapper.selectById(id);
        if (fileDO == null) {
            throw exception(FILE_NOT_EXISTS);
        }
        return fileDO;
    }

    @Override
    public byte[] getFileContent(Long configId, String path) throws Exception {
        // 1. 驗證路徑合法性
        FilePathUtils.validatePath(path);

        // 2.1 取得客戶端
        FileClient client = fileConfigService.getFileClient(configId);
        Assert.notNull(client, "客戶端({}) 不能為空", configId);
        // 2.2 取得檔案內容
        return client.getContent(path);
    }

    @Override
    public InputStream getFileStream(Long configId, String path) throws Exception {
        // 1. 驗證路徑合法性
        FilePathUtils.validatePath(path);

        // 2.1 取得客戶端
        FileClient client = fileConfigService.getFileClient(configId);
        Assert.notNull(client, "客戶端({}) 不能為空", configId);
        // 2.2 開啟檔案流，由呼叫方關閉
        return client.getStream(path);
    }

    @Override
    public FileDO getFileByConfigIdAndPath(Long configId, String path) {
        return fileMapper.selectLatestByConfigIdAndPath(configId, path);
    }

}
