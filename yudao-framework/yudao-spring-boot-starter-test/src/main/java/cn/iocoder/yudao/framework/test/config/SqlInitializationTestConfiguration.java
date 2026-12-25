package cn.iocoder.yudao.framework.test.config;

import cn.iocoder.yudao.framework.test.core.util.H2TestFunctions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.sql.autoconfigure.init.SqlInitializationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.AbstractScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/**
 * SQL 初始化的測試 Configuration
 *
 * 為什麼不使用 org.springframework.boot.sql.autoconfigure.init.DataSourceInitializationConfiguration 呢？
 * 因為我們在單元測試會使用 spring.main.lazy-initialization 為 true，開啟延遲載入。此時，會導致 DataSourceInitializationConfiguration 初始化
 * 不過呢，目前類的實現程式碼，基本是複製 DataSourceInitializationConfiguration 的哈！
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnMissingBean(AbstractScriptDatabaseInitializer.class)
@ConditionalOnSingleCandidate(DataSource.class)
@ConditionalOnClass(name = "org.springframework.jdbc.datasource.init.DatabasePopulator")
@Lazy(value = false) // 禁止延遲載入
@EnableConfigurationProperties(SqlInitializationProperties.class)
public class SqlInitializationTestConfiguration {

	@Bean
	public DataSourceScriptDatabaseInitializer dataSourceScriptDatabaseInitializer(DataSource dataSource,
																				   SqlInitializationProperties initializationProperties) {
		DatabaseInitializationSettings settings = createFrom(initializationProperties);
		return new DataSourceScriptDatabaseInitializer(dataSource, settings) {

			@Override
			protected void customize(ResourceDatabasePopulator populator) {
				// 執行指令碼前，先註冊 H2 函式：指令碼和之後的測試 SQL 都能使用。只有要執行指令碼時才會走到這裡，初始化被關閉時不註冊
				H2TestFunctions.register(getDataSource());
				super.customize(populator);
			}

		};
	}

	static DatabaseInitializationSettings createFrom(SqlInitializationProperties properties) {
		DatabaseInitializationSettings settings = new DatabaseInitializationSettings();
		settings.setSchemaLocations(properties.getSchemaLocations());
		settings.setDataLocations(properties.getDataLocations());
		settings.setContinueOnError(properties.isContinueOnError());
		settings.setSeparator(properties.getSeparator());
		settings.setEncoding(properties.getEncoding());
		settings.setMode(properties.getMode());
		return settings;
	}

}
