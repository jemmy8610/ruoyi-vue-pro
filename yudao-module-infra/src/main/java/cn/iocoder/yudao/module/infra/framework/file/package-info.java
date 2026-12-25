/**
 * 檔案客戶端，支援多種儲存器
 *
 * 1. local：本地磁碟
 * 2. ftp：FTP 伺服器
 * 3. sftp：SFTP 伺服器
 * 4. db：資料庫
 * 5. s3：支援 S3 協議的雲端儲存服務，例如說 MinIO、RustFS、阿里雲、華為雲、騰訊雲、七牛雲等等
 *
 * @author 芋道原始碼
 */
package cn.iocoder.yudao.module.infra.framework.file;