package cn.iocoder.yudao.module.infra.framework.file.core.client.sftp;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.ftp.FtpConfig;
import cn.hutool.extra.ssh.JschRuntimeException;
import cn.hutool.extra.ssh.Sftp;
import cn.iocoder.yudao.module.infra.framework.file.core.client.AbstractFileClient;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.SftpException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Sftp 檔案客戶端
 *
 * @author 芋道原始碼
 */
public class SftpFileClient extends AbstractFileClient<SftpFileClientConfig> {

    /**
     * 連線超時時間，單位：毫秒
     */
    private static final Long CONNECTION_TIMEOUT = 3000L;
    /**
     * 讀寫超時時間，單位：毫秒
     */
    private static final Long SO_TIMEOUT = 10000L;

    static {
        // 某些舊的 sftp 伺服器僅支援 ssh-dss 協議，該協議並不安全，預設不支援該協議，按需新增
        JSch.setConfig("server_host_key", JSch.getConfig("server_host_key") + ",ssh-dss");
    }

    private Sftp sftp;

    public SftpFileClient(Long id, SftpFileClientConfig config) {
        super(id, config);
    }

    @Override
    protected void doInit() {
        // 初始化 Sftp 物件
        FtpConfig ftpConfig = new FtpConfig(config.getHost(), config.getPort(), config.getUsername(), config.getPassword(),
                CharsetUtil.CHARSET_UTF_8, null, null);
        ftpConfig.setConnectionTimeout(CONNECTION_TIMEOUT);
        ftpConfig.setSoTimeout(SO_TIMEOUT);
        this.sftp = new Sftp(ftpConfig);
    }

    @Override
    public String upload(byte[] content, String path, String type) {
        // 執行寫入
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        reconnectIfTimeout();
        sftp.mkDirs(dir); // 需要建立父目錄，不然會報錯
        boolean success = sftp.upload(dir, fileName, new ByteArrayInputStream(content));
        if (!success) {
            throw new JschRuntimeException(StrUtil.format("上傳檔案到目標目錄 ({}) 失敗", filePath));
        }
        // 拼接返回路徑
        return super.formatFileUrl(config.getDomain(), path);
    }

    @Override
    public String upload(InputStream content, long size, String path, String type) {
        // 執行寫入：使用獨立通道邊讀邊寫，完成後斷開通道
        String filePath = getFilePath(path);
        String fileName = FileUtil.getName(filePath);
        String dir = StrUtil.removeSuffix(filePath, fileName);
        Sftp streamSftp = openStreamSftp();
        try {
            streamSftp.mkDirs(dir); // 需要建立父目錄，不然會報錯
            streamSftp.upload(dir, fileName, content);
        } finally {
            streamSftp.close();
        }
        // 拼接返回路徑
        return super.formatFileUrl(config.getDomain(), path);
    }

    @Override
    public void delete(String path) {
        String filePath = getFilePath(path);
        reconnectIfTimeout();
        sftp.delFile(filePath);
    }

    @Override
    public byte[] getContent(String path) {
        String filePath = getFilePath(path);
        reconnectIfTimeout();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        sftp.download(filePath, output);
        return output.toByteArray();
    }

    @Override
    public InputStream getStream(String path) {
        // 讀取流期間會佔用通道，使用同一會話下的獨立通道；關閉流時斷開通道
        Sftp streamSftp = openStreamSftp();
        try {
            InputStream input = streamSftp.getClient().get(getFilePath(path));
            return new FilterInputStream(input) {

                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        streamSftp.close();
                    }
                }

            };
        } catch (SftpException ex) {
            streamSftp.close();
            throw new JschRuntimeException(ex);
        } catch (RuntimeException ex) {
            streamSftp.close();
            throw ex;
        }
    }

    /**
     * 開啟檔案流讀寫使用的獨立通道：ChannelSftp 不是執行緒安全的，傳輸期間不佔用共享通道
     *
     * @return 基於獨立通道的 Sftp，使用完成後關閉
     */
    synchronized Sftp openStreamSftp() {
        reconnectIfTimeout();
        try {
            ChannelSftp channel = (ChannelSftp) sftp.getClient().getSession().openChannel("sftp");
            channel.connect(CONNECTION_TIMEOUT.intValue());
            return new Sftp(channel, CharsetUtil.CHARSET_UTF_8);
        } catch (JSchException ex) {
            throw new JschRuntimeException(ex);
        }
    }

    private String getFilePath(String path) {
        // 遠端路徑固定使用 /，不隨服務端作業系統變化（Windows 的 \ 會被 JSch 當作轉義符）
        return config.getBasePath() + StrUtil.SLASH + path;
    }

    private synchronized void reconnectIfTimeout() {
        sftp.reconnectIfTimeout();
    }

}
