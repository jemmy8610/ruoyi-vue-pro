package cn.iocoder.yudao.framework.lock4j.core;

/**
 * Lock4j Redis Key 列舉類
 *
 * @author 芋道原始碼
 */
public interface Lock4jRedisKeyConstants {

    /**
     * 分散式鎖
     *
     * KEY 格式：lock4j:%s // 引數來自 DefaultLockKeyBuilder 類
     * VALUE 資料格式：HASH // RLock.class：Redisson 的 Lock 鎖，使用 Hash 資料結構
     * 過期時間：不固定
     */
    String LOCK4J = "lock4j:%s";

}
