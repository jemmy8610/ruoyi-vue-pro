package cn.iocoder.yudao.module.infra.framework.file.core.client.ftp;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ftp.FtpConfig;
import cn.hutool.extra.ftp.FtpException;
import cn.hutool.extra.ftp.FtpMode;
import cn.iocoder.yudao.module.infra.framework.file.core.client.AbstractFileClient;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Ftp 檔案客戶端
 *
 * @author 芋道原始碼
 */
public class FtpFileClient extends AbstractFileClient<FtpFileClientConfig> {

    /**
     * 連線超時時間，單位：毫秒
     */
    private static final Long CONNECTION_TIMEOUT = 3000L;
    /**
     * 讀寫超時時間，單位：毫秒
     */
    private static final Long SO_TIMEOUT = 10000L;

    private FtpConfig ftpConfig;
    private Ftp ftp;

    public FtpFileClient(Long id, FtpFileClientConfig config) {
        super(id, config);
    }

    @Override
    protected void doInit() {
        // 初始化 Ftp 物件：https://gitee.com/zhijiantianya/yudao-cloud/pulls/207/
        ftpConfig = new FtpConfig(config.getHost(), config.getPort(), config.getUsername(), config.getPassword(),
                CharsetUtil.CHARSET_UTF_8, null, null);
        ftpConfig.setConnectionTimeout(CONNECTION_TIMEOUT);
        ftpConfig.setSoTimeout(SO_TIMEOUT);
        this.ftp = createFtp();
    }

    /**
     * 建立 Ftp 連線；檔案流讀寫期間會佔用資料連線，使用獨立連線，不阻塞共享連線上的其它操作
     *
     * @return Ftp 連線
     */
    Ftp createFtp() {
        return new Ftp(ftpConfig, FtpMode.valueOf(config.getMode()));
    }

    @Override
    public String upload(byte[] content, String path, String type) {
        // 執行寫入
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        reconnectIfTimeout();
        boolean success = ftp.upload(dir, fileName, new ByteArrayInputStream(content)); // 不需要主動建立目錄，ftp 內部已經處理（見原始碼）
        if (!success) {
            throw new FtpException(StrUtil.format("上傳檔案到目標目錄 ({}) 失敗", filePath));
        }
        // 拼接返回路徑
        return super.formatFileUrl(config.getDomain(), path);
    }

    @Override
    public String upload(InputStream content, long size, String path, String type) throws IOException {
        // 執行寫入：使用獨立連線邊讀邊寫，完成後釋放連線
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        try (Ftp streamFtp = createFtp()) {
            boolean success = streamFtp.upload(dir, fileName, content); // 不需要主動建立目錄，ftp 內部已經處理（見原始碼）
            if (!success) {
                throw new FtpException(StrUtil.format("上傳檔案到目標目錄 ({}) 失敗", filePath));
            }
        }
        // 拼接返回路徑
        return super.formatFileUrl(config.getDomain(), path);
    }

    @Override
    public void delete(String path) {
        String filePath = getFilePath(path);
        reconnectIfTimeout();
        ftp.delFile(filePath);
    }

    @Override
    public byte[] getContent(String path) {
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        reconnectIfTimeout();
        ftp.download(dir, fileName, out);
        return out.toByteArray();
    }

    @Override
    public InputStream getStream(String path) throws IOException {
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        // 讀取流期間會佔用資料連線，使用獨立連線；關閉流時結束傳輸並釋放連線
        Ftp streamFtp = createFtp();
        try {
            FTPClient client = streamFtp.getClient();
            if (!streamFtp.cd(dir)) {
                // 目錄不存在（550）按檔案不存在返回 null，由呼叫方按 404 處理；其它失敗仍丟擲
                if (client.getReplyCode() == FTPReply.FILE_UNAVAILABLE) {
                    IoUtil.close(streamFtp);
                    return null;
                }
                throw new FtpException(StrUtil.format("切換到目錄 ({}) 失敗：{}", dir, client.getReplyString()));
            }
            client.setFileType(FTPClient.BINARY_FILE_TYPE);
            InputStream input = client.retrieveFileStream(fileName);
            if (input == null) {
                // 檔案不存在或不可用（550）返回 null；連線、傳輸等其它失敗仍丟擲
                if (client.getReplyCode() == FTPReply.FILE_UNAVAILABLE) {
                    IoUtil.close(streamFtp);
                    return null;
                }
                throw new FtpException(StrUtil.format("讀取檔案 ({}) 失敗：{}", filePath, client.getReplyString()));
            }
            return new FilterInputStream(input) {

                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                        client.completePendingCommand();
                    } finally {
                        IoUtil.close(streamFtp);
                    }
                }

            };
        } catch (IOException | RuntimeException ex) {
            IoUtil.close(streamFtp);
            throw ex;
        }
    }

    private String getFilePath(String path) {
        return config.getBasePath() + StrUtil.SLASH + path;
    }

    private synchronized void reconnectIfTimeout() {
        ftp.reconnectIfTimeout();
    }

}
