package cn.iocoder.yudao.framework.datapermission.core.aop;

import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import lombok.Getter;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.core.MethodClassKey;
import org.springframework.core.annotation.AnnotationUtils;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link DataPermission} 註解的攔截器
 * 1. 在執行方法前，將 @DataPermission 註解入棧
 * 2. 在執行方法後，將 @DataPermission 註解出棧
 *
 * @author 芋道原始碼
 */
@DataPermission // 該註解，用於 {@link DATA_PERMISSION_NULL} 的空物件
public class DataPermissionAnnotationInterceptor implements MethodInterceptor {

    /**
     * DataPermission 空物件，用於方法無 {@link DataPermission} 註解時，使用 DATA_PERMISSION_NULL 進行佔位
     */
    static final DataPermission DATA_PERMISSION_NULL = DataPermissionAnnotationInterceptor.class.getAnnotation(DataPermission.class);

    @Getter
    private final Map<MethodClassKey, DataPermission> dataPermissionCache = new ConcurrentHashMap<>();

    @Override
    public Object invoke(MethodInvocation methodInvocation) throws Throwable {
        // 入棧
        DataPermission dataPermission = this.findAnnotation(methodInvocation);
        if (dataPermission != null) {
            DataPermissionContextHolder.add(dataPermission);
        }
        try {
            // 執行邏輯
            return methodInvocation.proceed();
        } finally {
            // 出棧
            if (dataPermission != null) {
                DataPermissionContextHolder.remove();
            }
        }
    }

    /**
     * 獲得方法生效的 @DataPermission 註解
     *
     * 先找方法，再找類。按方法和目標類快取結果，沒有註解時快取 DATA_PERMISSION_NULL 佔位，避免重複解析。
     */
    private DataPermission findAnnotation(MethodInvocation methodInvocation) {
        // 1. 從快取中取得
        Method method = methodInvocation.getMethod();
        Object targetObject = methodInvocation.getThis();
        Class<?> clazz = targetObject != null ? targetObject.getClass() : method.getDeclaringClass();
        MethodClassKey methodClassKey = new MethodClassKey(method, clazz);
        DataPermission dataPermission = dataPermissionCache.get(methodClassKey);
        if (dataPermission != null) {
            return dataPermission != DATA_PERMISSION_NULL ? dataPermission : null;
        }

        // 2.1 從方法中取得
        dataPermission = AnnotationUtils.findAnnotation(method, DataPermission.class);
        // 2.2 從類上取得
        if (dataPermission == null) {
            dataPermission = AnnotationUtils.findAnnotation(clazz, DataPermission.class);
        }
        // 2.3 新增到快取中
        dataPermissionCache.put(methodClassKey, dataPermission != null ? dataPermission : DATA_PERMISSION_NULL);
        return dataPermission;
    }

}
