package cn.iocoder.yudao.framework.tenant.core.util;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import com.google.common.base.Suppliers;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

import static cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * 多租戶 Util
 *
 * @author 芋道原始碼
 */
public class TenantUtils {

    /**
     * 平台共享資料的租戶編號；不是未設定租戶上下文時的 null
     */
    public static final Long GLOBAL_TENANT_ID = 0L;

    /**
     * 多租戶開關，首次使用時讀取並快取
     */
    private static final Supplier<Boolean> TENANT_ENABLE = Suppliers.memoize(
            () -> !Boolean.FALSE.equals(SpringUtil.getProperty("yudao.tenant.enable", Boolean.class, true)));

    /**
     * 判斷是否開啟多租戶
     *
     * @return 是否開啟多租戶
     */
    public static boolean isTenantEnable() {
        return TENANT_ENABLE.get();
    }

    /**
     * 使用指定租戶，執行對應的邏輯
     *
     * 注意，如果目前是忽略租戶的情況下，會被強制設定成不忽略租戶
     * 當然，執行完成後，還是會恢復回去
     *
     * @param tenantId 租戶編號
     * @param runnable 邏輯
     */
    public static void execute(Long tenantId, Runnable runnable) {
        Long oldTenantId = TenantContextHolder.getTenantId();
        Boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setTenantId(tenantId);
            TenantContextHolder.setIgnore(false);
            // 執行邏輯
            runnable.run();
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 使用指定租戶，執行對應的邏輯
     *
     * 注意，如果目前是忽略租戶的情況下，會被強制設定成不忽略租戶
     * 當然，執行完成後，還是會恢復回去
     *
     * @param tenantId 租戶編號
     * @param callable 邏輯
     * @return 結果
     */
    public static <V> V execute(Long tenantId, Callable<V> callable) {
        Long oldTenantId = TenantContextHolder.getTenantId();
        Boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setTenantId(tenantId);
            TenantContextHolder.setIgnore(false);
            // 執行邏輯
            return callable.call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 忽略租戶，執行對應的邏輯
     *
     * @param runnable 邏輯
     */
    public static void executeIgnore(Runnable runnable) {
        Boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            // 執行邏輯
            runnable.run();
        } finally {
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 忽略租戶，執行對應的邏輯
     *
     * @param callable 邏輯
     * @return 結果
     */
    public static <V> V executeIgnore(Callable<V> callable) {
        Boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            // 執行邏輯
            return callable.call();
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 將多租戶編號，新增到 header 中
     *
     * @param headers HTTP 請求 headers
     * @param tenantId 租戶編號
     */
    public static void addTenantHeader(Map<String, String> headers, Long tenantId) {
        if (tenantId != null) {
            headers.put(HEADER_TENANT_ID, tenantId.toString());
        }
    }

}
