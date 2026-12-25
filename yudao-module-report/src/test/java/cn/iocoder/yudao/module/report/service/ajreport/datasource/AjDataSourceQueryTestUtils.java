package cn.iocoder.yudao.module.report.service.ajreport.datasource;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.mockito.Mockito;

import java.util.EnumMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.when;

/**
 * 取數鏈路測試的工具類：AjDataSourceService 為 Mock 時，按真實規則把取數路由到執行器
 *
 * 執行器可以是真實例項，也可以是 {@link #mockExecutor} 建立的 Mock：後者按 family 路由、取數分頁按真實方法執行，
 * 只有建立連線、發請求的低層方法是 Mock，用例照常對它們打樁、驗證
 *
 * @author 芋道原始碼
 */
public class AjDataSourceQueryTestUtils {

    /**
     * 建立執行器的 Mock：用配置呼叫構造方法（取數分頁讀取 max-rows），getFamily、取數按真實方法執行
     */
    public static <T extends AjDataSourceExecutor> T mockExecutor(Class<T> clazz, AjReportProperties properties) {
        T executor = Mockito.mock(clazz, Mockito.withSettings().useConstructor(properties));
        stubExecutor(executor);
        return executor;
    }

    /**
     * 執行器的 Mock 重設後，重新讓 getFamily、取數按真實方法執行
     */
    public static void stubExecutor(AjDataSourceExecutor executor) {
        doCallRealMethod().when(executor).getFamily();
        doCallRealMethod().when(executor).query(nullable(Long.class), any(AjDataSourceTypeEnum.class),
                any(JSONObject.class), any(AjDataSourceQuery.class));
    }

    /**
     * 讓 Mock 的 AjDataSourceService 按真實規則取數：按資料來源型別的 family 交給執行器，連線配置取資料來源的 config；
     * 不驗證字典（由 AjDataSourceServiceImplTest 覆蓋）
     */
    public static void routeQuery(AjDataSourceService dataSourceService, AjDataSourceExecutor... executors) {
        Map<AjDataSourceTypeEnum.Family, AjDataSourceExecutor> executorMap = new EnumMap<>(AjDataSourceTypeEnum.Family.class);
        for (AjDataSourceExecutor executor : executors) {
            executorMap.put(executor.getFamily(), executor);
            if (Mockito.mockingDetails(executor).isMock()) { // 上面呼叫了 getFamily：清掉，不影響用例驗證執行器的呼叫
                Mockito.clearInvocations(executor);
            }
        }
        when(dataSourceService.query(any(AjDataSourceDO.class), any(AjDataSourceQuery.class))).thenAnswer(invocation -> {
            AjDataSourceDO dataSource = invocation.getArgument(0);
            AjDataSourceTypeEnum type = AjDataSourceTypeEnum.of(dataSource.getType());
            JSONObject config = JSON.parseObject(StrUtil.blankToDefault(dataSource.getConfig(), "{}"));
            return executorMap.get(type.getFamily()).query(dataSource.getId(), type, config, invocation.getArgument(1));
        });
        when(dataSourceService.query(any(AjDataSourceTypeEnum.class), any(JSONObject.class), any(AjDataSourceQuery.class)))
                .thenAnswer(invocation -> {
                    AjDataSourceTypeEnum type = invocation.getArgument(0);
                    return executorMap.get(type.getFamily()).query(null, type, invocation.getArgument(1), invocation.getArgument(2));
                });
    }

}
