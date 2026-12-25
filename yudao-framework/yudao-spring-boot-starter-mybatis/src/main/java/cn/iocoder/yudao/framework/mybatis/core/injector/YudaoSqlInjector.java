package cn.iocoder.yudao.framework.mybatis.core.injector;

import cn.iocoder.yudao.framework.mybatis.core.util.CaseInsensitiveResultMap;
import com.baomidou.mybatisplus.core.injector.AbstractMethod;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.github.yulichang.injector.MPJSqlInjector;
import com.github.yulichang.method.mp.SelectMaps;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.session.Configuration;

import java.util.List;

/**
 * 自定義 SQL 注入器
 *
 * 在 MyBatis Plus Join 的 {@link MPJSqlInjector} 基礎上，將 selectMaps 的結果行替換為 {@link CaseInsensitiveResultMap}，
 * 解決 PostgreSQL、Oracle 等資料庫列標籤大小寫摺疊，導致按固定 key 取不到值的問題；
 * 並增加鎖定讀使用的內建查詢 {@link SelectForUpdateMethod}
 *
 * @author 芋道原始碼
 */
public class YudaoSqlInjector extends MPJSqlInjector {

    @Override
    public List<AbstractMethod> getMethodList(Configuration configuration, Class<?> mapperClass, TableInfo tableInfo) {
        List<AbstractMethod> methods = super.getMethodList(configuration, mapperClass, tableInfo);
        methods.replaceAll(method -> method instanceof SelectMaps ? new CaseInsensitiveSelectMaps() : method);
        for (SelectForUpdateMethod.Kind kind : SelectForUpdateMethod.Kind.values()) {
            methods.add(new SelectForUpdateMethod(kind));
        }
        return methods;
    }

    /**
     * 結果行為 {@link CaseInsensitiveResultMap} 的 selectMaps
     *
     * 僅修改結果型別，SQL 仍由 MyBatis Plus Join 的 {@link SelectMaps} 生成，相容 MPJ 的 Wrapper
     */
    private static class CaseInsensitiveSelectMaps extends SelectMaps {

        @Override
        protected MappedStatement addSelectMappedStatementForOther(Class<?> mapperClass, String id, SqlSource sqlSource,
                                                                   Class<?> resultType) {
            return super.addSelectMappedStatementForOther(mapperClass, id, sqlSource, CaseInsensitiveResultMap.class);
        }

    }

}
