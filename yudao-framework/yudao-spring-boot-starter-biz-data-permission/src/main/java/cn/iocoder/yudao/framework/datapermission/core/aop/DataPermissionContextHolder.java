package cn.iocoder.yudao.framework.datapermission.core.aop;

import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import com.alibaba.ttl.TransmittableThreadLocal;

import java.util.LinkedList;
import java.util.List;

/**
 * {@link DataPermission} 註解的 Context 上下文
 *
 * @author 芋道原始碼
 */
public class DataPermissionContextHolder {

    /**
     * 使用 List 的原因，可能存在方法的巢狀呼叫
     *
     * 1. 直接建立子執行緒時，不繼承，使用空 List。避免執行緒池中懶建立的執行緒，永久保留建立時的 DataPermission
     * 2. TtlRunnable、TtlCallable 傳遞時，複製一份 List。避免父子執行緒共享同一個 List，導致子執行緒的入棧、出棧影響父執行緒
     */
    private static final ThreadLocal<LinkedList<DataPermission>> DATA_PERMISSIONS =
            TransmittableThreadLocal.withInitialAndCopier(LinkedList::new,
                    parentValue -> new LinkedList<>(), parentValue -> new LinkedList<>(parentValue));

    /**
     * 獲得目前的 DataPermission 註解
     *
     * @return DataPermission 註解
     */
    public static DataPermission get() {
        return DATA_PERMISSIONS.get().peekLast();
    }

    /**
     * 入棧 DataPermission 註解
     *
     * @param dataPermission DataPermission 註解
     */
    public static void add(DataPermission dataPermission) {
        DATA_PERMISSIONS.get().addLast(dataPermission);
    }

    /**
     * 出棧 DataPermission 註解
     *
     * @return DataPermission 註解
     */
    public static DataPermission remove() {
        DataPermission dataPermission = DATA_PERMISSIONS.get().removeLast();
        // 無元素時，清空 ThreadLocal
        if (DATA_PERMISSIONS.get().isEmpty()) {
            DATA_PERMISSIONS.remove();
        }
        return dataPermission;
    }

    /**
     * 獲得所有 DataPermission
     *
     * @return DataPermission 佇列
     */
    public static List<DataPermission> getAll() {
        return DATA_PERMISSIONS.get();
    }

    /**
     * 清空上下文
     *
     * 目前僅僅用於單測
     */
    public static void clear() {
        DATA_PERMISSIONS.remove();
    }

}
