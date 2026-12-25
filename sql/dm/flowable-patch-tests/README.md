# Flowable 達夢補丁迴歸測試

本目錄是獨立的 Maven 測試工程，直接編譯同級 `flowable-patch-${flowable.version}` 補丁目錄的原始碼，驗證補丁本身。它不加入主工程模組，不參與業務預設構建，也不要複製到業務模組。

補丁安裝請閱讀專案文件《工作流（達夢適配）》，本文只說明如何測試。

## 1. 版本矩陣

| Profile | JDK | Spring Boot | Flowable | 被測補丁 |
| --- | --- | --- | --- | --- |
| `jdk8` | JDK8 | 2.7.18 | 6.8.0 | `flowable-patch-6.8.0` |
| 預設 | JDK17 或 JDK25 | 3.5.15 | 8.0.0 | `flowable-patch-8.0.0` |
| `sb4` | JDK25 | 4.1.1 | 8.0.0 | `flowable-patch-8.0.0` |

各組合的編譯輸出位於 `target/<Spring Boot 版本>-<Flowable 版本>`，互不覆蓋。

## 2. 準備資料庫

先建立獨立的非生產測試帳號，只授予該測試 schema 的建表許可權，**不要使用生產庫**。6.8.0 與 8.0.0 請使用不同帳號/schema 分別測試，不能在同一工作流 schema 混跑兩個 Flowable 版本。

透過環境變數指定資料庫，密碼由本地環境提供，不寫入 Git：

```bash
export DM_JDBC_URL='jdbc:dm://127.0.0.1:15236'
export DM_JDBC_USER='FLOWABLE_TEST'
export DM_JDBC_PASSWORD='本地測試密碼'
```

## 3. 執行測試

在 `ruoyi-vue-pro` 倉庫根目錄（包含 `sql/` 目錄的一級）執行：

```bash
# 使用 JDK8：Spring Boot 2.7.18 + Flowable 6.8.0
mvn -f sql/dm/flowable-patch-tests/pom.xml -Pjdk8 test

# 使用 JDK17 或 JDK25：Spring Boot 3.5.15 + Flowable 8.0.0
mvn -f sql/dm/flowable-patch-tests/pom.xml test

# 使用 JDK25：Spring Boot 4.1.1 + Flowable 8.0.0
mvn -f sql/dm/flowable-patch-tests/pom.xml -Psb4 test
```

未配置 `DM_JDBC_URL` 時，只執行基於 H2 的非達夢檢查（其它資料庫不受補丁影響；6.8.0 另檢查 SPI 註冊順序），真實達夢用例會在 Maven 輸出中顯示為 `Skipped`。此時**不能據此認定達夢適配透過**；驗收時應確認真實達夢用例沒有被跳過。

## 4. 測試覆蓋與邊界

覆蓋 Spring Boot 自動裝配（不手工關閉應用級 Liquibase）、首次建表與保持 `flowable.database-schema-update: true` 的重複啟動、流程部署/發起/兩級審批、退回與拒絕、取消、長文字和布林變數、歷史與分頁、事務回滾、並行閘道器、定時 Job 執行、DMN 建表與決策，以及自動裝配後一次部署多個 DMN/事件定義。6.8.0 另覆蓋 Oracle/DM 兩種 SPI 註冊順序，以及 DM 後設資料與布林型別識別。

不包含完整芋道 Web 服務（微服務的閘道器、註冊中心等）及前端瀏覽器驗收，也不代表已驗證所有流程模型、併發效能、跨版本歷史庫升級，或所有第三方 Flowable 用法。補丁合併到業務模組後，仍需在實際專案中驗證啟動及流程功能。

## 5. 實現說明

- 兩個版本的 `DmFlowableConfiguration` 保持一致。透過 Spring `BeanPostProcessor`，在各個 Flowable 引擎配置 Bean 初始化前，按引擎實際連線的 JDBC 後設資料識別達夢，設定工作流 Oracle 方言及普通插入，覆蓋主引擎和 Spring 事件/DMN 子引擎。不修改 Flowable 原類，不替換全域性 MyBatis `DatabaseIdProvider`，不依賴資料來源名稱或 `yudao.dameng.enabled` 開關。
- 對達夢關閉 `INSERT ALL` 批次插入，避免部分 DM8 環境下普通使用者訪問 `SYS.SYSDUAL2` 失敗，無需給業務帳號授予 DBA。僅關閉主引擎不夠，子引擎會將自己的批次實體重新註冊到共享 SQL 工廠。代價是批次寫入吞吐可能降低，需按實際負載壓測。
- 補丁只處理 Spring 管理的 Flowable 配置 Bean。手動 `new` 的非 Bean 配置、獨立接入的其它引擎不會被自動覆蓋，需要自行設定方言及插入策略。
- 僅 6.8.0 使用 Liquibase SPI 註冊 `DmDatabase extends OracleDatabase`，複用 Oracle 的欄位、布林值及 schema 識別邏輯，不覆蓋 `BooleanType`。註冊短名為獨立的 `dm`，避免與原生 Oracle 實現競爭同一個註冊鍵；Flowable 方言仍為 `oracle`，兩者是不同機制。Flowable 6.8.0 自帶的環境後處理器預設關閉 Spring Boot 應用級 Liquibase，內部事件/DMN 的 Liquibase 建表仍正常執行。
- 8.0.0 的事件/DMN 已改用 SQL 指令碼，補丁僅包含 Spring 配置，不引入 Liquibase。若額外加入 Liquibase 依賴，Boot 3 會預設查詢應用級 changelog 導致啟動失敗；不要用 `spring.liquibase.enabled=false` 掩蓋該問題。
- DM 的 `COMPATIBLE_MODE` 是資料庫配置，`oracle` 是 Flowable 方言，兩者不是同一設定。不要在已有庫上直接更換方言、重建表或混用兩個 Flowable 版本；升級現有工作流資料庫須另行備份、驗證官方升級指令碼，補丁不是升級指令碼。
