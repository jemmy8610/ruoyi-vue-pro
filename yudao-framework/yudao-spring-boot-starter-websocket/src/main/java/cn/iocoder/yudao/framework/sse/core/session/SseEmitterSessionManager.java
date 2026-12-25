package cn.iocoder.yudao.framework.sse.core.session;

import cn.iocoder.yudao.framework.sse.core.codec.SseEventEncoder;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * SSE 連線管理器
 *
 * 1. 雙索引：connectionId → 連線；tenantId:userType:userId → connectionId 集合；變更在同一把鎖內完成，查詢無鎖
 * 2. 同一使用者、同一 clientId 重新連線時，替換舊連線
 * 3. 清理：{@link #remove(String)} 冪等，SseEmitter 回撥、傳送異常、心跳兜底掃描、停機統一呼叫
 *
 * @author 芋道原始碼
 */
@Slf4j
public class SseEmitterSessionManager {

    /**
     * 等待傳送鎖的超時時間，單位：毫秒
     */
    private final long sendTimeoutMillis;

    /**
     * connectionId 與連線的對映
     */
    private final ConcurrentMap<String, SseConnection> connections = new ConcurrentHashMap<>();
    /**
     * 使用者與 connectionId 的對映
     *
     * key：tenantId:userType:userId
     * value：connectionId 集合；單使用者連線數很少，使用 CopyOnWriteArraySet 支援無鎖查詢
     */
    private final ConcurrentMap<String, Set<String>> userConnectionIds = new ConcurrentHashMap<>();
    /**
     * 索引鎖：保證 {@link #connections}、{@link #userConnectionIds} 兩個索引的變更原子一致；查詢不加鎖
     */
    private final Object indexLock = new Object();

    /**
     * 是否已停機，停機後拒絕新連線
     */
    private volatile boolean shutdown;

    public SseEmitterSessionManager(long sendTimeoutMillis) {
        this.sendTimeoutMillis = sendTimeoutMillis;
    }

    /**
     * 註冊連線
     *
     * @param connection 連線
     * @return 是否註冊成功；已停機時返回 false
     */
    public boolean register(SseConnection connection) {
        if (shutdown) {
            return false;
        }
        connection.setCloseHandler(reason -> close(connection, reason));
        // 1. 加入索引。在鎖內檢查是否已關閉：關閉回撥總是先 markClosed 再 remove，所以不會殘留
        SseConnection replaced;
        synchronized (indexLock) {
            if (connection.isClosed()) {
                return false;
            }
            // 1.1 同一 clientId 的舊連線，會被替換
            replaced = findByClientId(getUserConnections(connection.getUserKey()), connection.getClientId());
            if (replaced != null) {
                removeIndex(replaced);
            }
            // 1.2 加入索引
            connections.put(connection.getConnectionId(), connection);
            userConnectionIds.computeIfAbsent(connection.getUserKey(), key -> new CopyOnWriteArraySet<>())
                    .add(connection.getConnectionId());
        }
        // 2. 在鎖外關閉舊連線：會傳送 close 事件，涉及網路 IO
        if (replaced != null) {
            close(replaced, SseCloseReasonEnum.REPLACED);
        }
        // 3. 註冊期間已停機，回滾註冊，避免殘留
        if (shutdown) {
            remove(connection);
            return false;
        }
        return true;
    }

    /**
     * 獲得指定使用者的連線列表，呼叫方需持有 {@link #indexLock}
     */
    private List<SseConnection> getUserConnections(String userKey) {
        Set<String> ids = userConnectionIds.get(userKey);
        if (CollUtil.isEmpty(ids)) {
            return new ArrayList<>();
        }
        List<SseConnection> result = new ArrayList<>(ids.size());
        ids.forEach(id -> {
            SseConnection connection = connections.get(id);
            if (connection != null) {
                result.add(connection);
            }
        });
        return result;
    }

    private static SseConnection findByClientId(List<SseConnection> connections, String clientId) {
        if (StrUtil.isEmpty(clientId)) {
            return null;
        }
        return CollUtil.findOne(connections, connection -> ObjUtil.equals(connection.getClientId(), clientId));
    }

    /**
     * 移除連線，冪等，重複呼叫安全
     *
     * @param connectionId 連線編號
     */
    public void remove(String connectionId) {
        if (connectionId == null) {
            return;
        }
        synchronized (indexLock) {
            SseConnection connection = connections.get(connectionId);
            if (connection != null) {
                removeIndex(connection);
            }
        }
    }

    /**
     * 移除連線，冪等，重複呼叫安全
     *
     * @param connection 連線
     */
    public void remove(SseConnection connection) {
        synchronized (indexLock) {
            removeIndex(connection);
        }
    }

    /**
     * 移除索引，呼叫方需持有 {@link #indexLock}
     *
     * @param connection 連線
     */
    private void removeIndex(SseConnection connection) {
        connections.remove(connection.getConnectionId(), connection);
        Set<String> ids = userConnectionIds.get(connection.getUserKey());
        if (ids == null) {
            return;
        }
        ids.remove(connection.getConnectionId());
        if (ids.isEmpty()) {
            userConnectionIds.remove(connection.getUserKey(), ids);
        }
    }

    /**
     * 服務端主動關閉連線：先傳送 close 事件，再 complete，最後移除
     *
     * @param connection 連線
     * @param reason 關閉原因
     */
    public void close(SseConnection connection, SseCloseReasonEnum reason) {
        if (!connection.markClosed()) {
            remove(connection);
            return;
        }
        try {
            // 儘量傳送 close 事件，失敗不影響後續清理；close 事件與 complete 在傳送鎖內完成，之後不會再傳送其他事件
            connection.closeWithLastEvent(SseEventEncoder.encodeClose(reason), sendTimeoutMillis);
        } catch (Exception ex) {
            log.debug("[close][連線({}) 關閉異常，原因({})]", connection.getConnectionId(), reason, ex);
        } finally {
            remove(connection);
        }
        log.info("[close][連線({}) 使用者({}) 已關閉，原因({})]", connection.getConnectionId(), connection.getUserKey(), reason);
    }

    /**
     * 連線已不可用（傳送失敗、慢客戶端），直接以異常結束並移除，不再傳送 close 事件
     *
     * @param connection 連線
     * @param ex 異常，可為空
     */
    public void abort(SseConnection connection, Throwable ex) {
        if (connection.markClosed()) {
            try {
                if (ex != null) {
                    connection.getEmitter().completeWithError(ex);
                } else {
                    connection.getEmitter().complete();
                }
            } catch (Exception closeEx) {
                log.debug("[abort][連線({}) 結束異常]", connection.getConnectionId(), closeEx);
            }
        }
        remove(connection);
    }

    /**
     * 停機：拒絕新連線，向全部連線傳送 close: SHUTDOWN 後 complete
     */
    public void shutdown() {
        shutdown = true;
        List<SseConnection> list = new ArrayList<>(connections.values());
        list.forEach(connection -> close(connection, SseCloseReasonEnum.SHUTDOWN));
        if (CollUtil.isNotEmpty(list)) {
            log.info("[shutdown][已關閉 {} 個 SSE 連線]", list.size());
        }
    }

    public boolean isShutdown() {
        return shutdown;
    }

    // ========== 查詢 ==========

    public SseConnection getConnection(String connectionId) {
        return connectionId != null ? connections.get(connectionId) : null;
    }

    /**
     * 獲得指定使用者的連線列表
     *
     * @param tenantId 租戶編號；為空時，匹配所有租戶
     * @param userType 使用者型別
     * @param userId 使用者編號
     * @return 連線列表
     */
    public List<SseConnection> getConnectionList(Long tenantId, Integer userType, Long userId) {
        if (tenantId != null) {
            Set<String> ids = userConnectionIds.get(SseConnection.buildUserKey(tenantId, userType, userId));
            if (CollUtil.isEmpty(ids)) {
                return Collections.emptyList();
            }
            List<SseConnection> result = new ArrayList<>(ids.size());
            ids.forEach(id -> {
                SseConnection connection = connections.get(id);
                if (connection != null) {
                    result.add(connection);
                }
            });
            return result;
        }
        return filter(null, userType, userId);
    }

    /**
     * 獲得指定使用者型別的連線列表
     *
     * @param tenantId 租戶編號；為空時，匹配所有租戶（系統級廣播）
     * @param userType 使用者型別
     * @return 連線列表
     */
    public List<SseConnection> getConnectionList(Long tenantId, Integer userType) {
        return filter(tenantId, userType, null);
    }

    public Collection<SseConnection> getConnections() {
        return Collections.unmodifiableCollection(connections.values());
    }

    public int getConnectionCount() {
        return connections.size();
    }

    /**
     * 按租戶、使用者型別、使用者編號過濾連線
     *
     * @param tenantId 租戶編號；為空時，不過濾租戶
     * @param userType 使用者型別
     * @param userId 使用者編號；為空時，不過濾使用者
     * @return 連線列表
     */
    private List<SseConnection> filter(Long tenantId, Integer userType, Long userId) {
        List<SseConnection> result = new ArrayList<>();
        for (SseConnection connection : connections.values()) {
            if (tenantId != null && ObjUtil.notEqual(tenantId, connection.getTenantId())) {
                continue;
            }
            if (ObjUtil.notEqual(userType, connection.getUserType())) {
                continue;
            }
            if (userId != null && ObjUtil.notEqual(userId, connection.getUserId())) {
                continue;
            }
            result.add(connection);
        }
        return result;
    }

}
