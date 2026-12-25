package cn.iocoder.yudao.framework.mybatis.config;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.mybatis.core.handler.DefaultDBFieldHandler;
import cn.iocoder.yudao.framework.mybatis.core.injector.YudaoSqlInjector;
import cn.iocoder.yudao.framework.mybatis.core.interceptor.ForUpdateInnerInterceptor;
import cn.iocoder.yudao.framework.mybatis.core.util.CaseInsensitiveResultMap;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.autoconfigure.ConfigurationCustomizer;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.core.incrementer.IKeyGenerator;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import com.baomidou.mybatisplus.core.injector.ISqlInjector;
import com.baomidou.mybatisplus.extension.incrementer.*;
import com.baomidou.mybatisplus.extension.parser.JsqlParserGlobal;
import com.baomidou.mybatisplus.extension.parser.cache.JdkSerialCaffeineJsqlParseCache;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.mapping.ResultMap;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.ObjectMapper;

/**
 * MyBaits 配置類
 *
 * @author 芋道原始碼
 */
@AutoConfiguration(before = MybatisPlusAutoConfiguration.class) // 目的：先於 MyBatis Plus 自動配置，避免 @MapperScan 可能掃描不到 Mapper 列印 warn 日誌
@MapperScan(value = "${yudao.info.base-package}", annotationClass = Mapper.class,
        lazyInitialization = "${mybatis.lazy-initialization:false}") // Mapper 懶載入，目前僅用於單元測試
public class YudaoMybatisAutoConfiguration {

    static {
        // 動態 SQL 智慧最佳化支援本地快取加速解析，更完善的租戶複雜 XML 動態 SQL 支援，靜態注入快取
        JsqlParserGlobal.setJsqlParseCache(new JdkSerialCaffeineJsqlParseCache(
                (cache) -> cache.maximumSize(1024)
                        .expireAfterWrite(5, TimeUnit.SECONDS))
        );
        // 特殊：Jackson3TypeHandler 先使用 JsonUtils 的 ObjectMapper（支援 LocalDateTime），避免使用 MyBatis Plus 預設的 ObjectMapper
        Jackson3TypeHandler.setObjectMapper(JsonUtils.getObjectMapper());
    }

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor mybatisPlusInterceptor = new MybatisPlusInterceptor();
        mybatisPlusInterceptor.addInnerInterceptor(new PaginationInnerInterceptor()); // 分頁外掛
        // 樂觀鎖外掛：帶 @Version 欄位、且版本值非空的實體更新會進行樂觀鎖檢查，其它實體不受影響
        mybatisPlusInterceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        // 鎖定讀外掛：需要位於末尾，在租戶、資料許可權、分頁等外掛改寫 SQL 之後，改寫 SQL Server 的行鎖
        mybatisPlusInterceptor.addInnerInterceptor(new ForUpdateInnerInterceptor());
        // ↓↓↓ 按需開啟，可能會影響到 updateBatch 的地方：例如說檔案設定管理 ↓↓↓
        // mybatisPlusInterceptor.addInnerInterceptor(new BlockAttackInnerInterceptor()); // 攔截沒有指定條件的 update 和 delete 語句
        return mybatisPlusInterceptor;
    }

    @Bean
    public MetaObjectHandler defaultMetaObjectHandler() {
        return new DefaultDBFieldHandler(); // 自動填充引數類
    }

    @Bean
    @Primary // 特殊：使用 @Primary 的原因，避免 MyBatis Plus Join 再建立 MPJSqlInjector 包裝它
    public ISqlInjector yudaoSqlInjector() {
        return new YudaoSqlInjector(); // selectMaps 的結果行，使用 CaseInsensitiveResultMap
    }

    @Bean
    public ConfigurationCustomizer caseInsensitiveResultMapConfigurationCustomizer() {
        // 註冊 CaseInsensitiveResultMap 的 resultMap，用於註解 SQL 的 @ResultMap
        return configuration -> configuration.addResultMap(new ResultMap.Builder(configuration,
                CaseInsensitiveResultMap.RESULT_MAP_ID, CaseInsensitiveResultMap.class, new ArrayList<>()).build());
    }

    // TODO @AI：我們能不能不解決這個問題，先留個 TODO 在哪裡記錄下，等神通的驅動解決 ；（畢竟它是少數者）
    // TODO 神通：等待神通 7.0.14 / oscarJDBC8-4.1.152（後設資料 7.20）後續驅動修復 typed LocalDateTime 毫秒誤讀、跨時區寫入偏移及 DST gap 讀取；
    //  專案先沿用 MyBatis 預設的 LocalDateTimeTypeHandler，升級驅動後需用真實訪談入口與小數秒、跨時區讀寫驗證，不承諾升級已修復

    @Bean
    @ConditionalOnProperty(prefix = "mybatis-plus.global-config.db-config", name = "id-type", havingValue = "INPUT")
    public IKeyGenerator keyGenerator(ConfigurableEnvironment environment) {
        DbType dbType = IdTypeEnvironmentPostProcessor.getDbType(environment);
        if (dbType != null) {
            switch (dbType) {
                case POSTGRE_SQL:
                case OSCAR: // 神通：與 PostgreSQL 相同，使用 nextval('序列名') 取得序列值
                    return new PostgreKeyGenerator();
                case ORACLE:
                case ORACLE_12C:
                    return new OracleKeyGenerator();
                case H2:
                    return new H2KeyGenerator();
                case KINGBASE_ES:
                    return new KingbaseKeyGenerator();
                case DM:
                    return new DmKeyGenerator();
            }
        }
        // 找不到合適的 IKeyGenerator 實現類
        throw new IllegalArgumentException(StrUtil.format("DbType{} 找不到合適的 IKeyGenerator 實現類", dbType));
    }

    @Bean
    public SmartInitializingSingleton jacksonTypeHandlerInitializer(ObjectProvider<ObjectMapper> objectMappers) {
        // 特殊：所有單例初始化後，設定 Jackson3TypeHandler 的 ObjectMapper，優先唯一或 @Primary 的 ObjectMapper，否則使用 JsonUtils 的
        // 原因：避免延遲初始化未設定、多個 ObjectMapper 時取到不支援 LocalDateTime 的，且不在建立 SqlSessionFactory 時取得 ObjectMapper。https://t.zsxq.com/KmPNU
        return () -> Jackson3TypeHandler.setObjectMapper(objectMappers.getIfUnique(JsonUtils::getObjectMapper));
    }

}
