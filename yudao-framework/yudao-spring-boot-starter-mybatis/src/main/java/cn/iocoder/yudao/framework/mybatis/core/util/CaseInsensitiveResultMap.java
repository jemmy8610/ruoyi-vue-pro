package cn.iocoder.yudao.framework.mybatis.core.util;

import org.springframework.util.LinkedCaseInsensitiveMap;

import java.util.Locale;

/**
 * key 大小寫不敏感的 MyBatis 查詢結果 Map
 *
 * 背景：使用 Map 接收查詢結果時，key 為 JDBC 返回的列標籤。PostgreSQL 等會將未加引號的列名、別名摺疊為小寫，
 * Oracle、達夢等會摺疊為大寫，導致 map.get("conversationId") 這類按固定 key 取值的程式碼，在 MySQL 以外的資料庫取不到值。
 *
 * 實現：基於 {@link LinkedCaseInsensitiveMap}，get / containsKey / remove 時忽略 key 的大小寫，
 * 同時保留原始的列標籤作為 key（遍歷、序列化時不變）。固定使用 {@link Locale#ROOT}，避免伺服器預設 Locale（例如土耳其語）影響 key 的匹配。
 *
 * 使用方式：由 MyBatis 直接建立結果行，Mapper 的返回型別仍宣告為 Map，業務無需感知該類
 * 1. MyBatis Plus 的 selectMaps：由 YudaoSqlInjector 注入，自動使用該類
 * 2. MyBatis Plus Join 的 selectJoinMaps 等：由 BaseMapperX 覆蓋，自動使用該類
 * 3. XML SQL：將 resultType 設定為該類
 * 4. 註解 SQL：新增 @ResultMap({@link #RESULT_MAP_ID})
 *
 * 注意：僅大小寫不同的多個 key，會合併為一個，保留後寫入的 key 和值
 *
 * @author 芋道原始碼
 * @see <a href="https://t.zsxq.com/kPvqm">星球討論：Map 查詢結果的跨資料庫相容問題</a>
 */
public class CaseInsensitiveResultMap<V> extends LinkedCaseInsensitiveMap<V> {

    /**
     * 註解 SQL 使用的 resultMap 編號
     *
     * 由 YudaoMybatisAutoConfiguration 註冊到 MyBatis 全域性配置；包含“.”，所以不會拼接 Mapper 的 namespace
     */
    public static final String RESULT_MAP_ID = "cn.iocoder.yudao.framework.mybatis.core.util.CaseInsensitiveResultMap";

    /**
     * 建立空的結果 Map
     *
     * 用途：MyBatis 透過無參構造方法，例項化結果行
     */
    public CaseInsensitiveResultMap() {
        super(Locale.ROOT);
    }

}
