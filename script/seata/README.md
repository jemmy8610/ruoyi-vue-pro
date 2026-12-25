# 分散式事務（可選接入）

基於 [Apache Seata](https://seata.apache.org/) 2.6.0 AT 模式的可選接入材料。專案預設**不啟用**：本目錄不是 Maven 模組，不參與預設構建，主工程的依賴、配置、業務表都不受影響。

接入後，`master`、`slave` 資料來源保持不變、不參與全域性事務，只有示例的 `seata_order`、`seata_account` 兩個資料來源由 Dynamic Datasource 包裝 Seata 代理。示例 `DemoSeataTradeService#placeOrder` 在同一個程序中，先在訂單庫建立訂單、再在帳戶庫扣減餘額，兩個庫的操作要麼都成功，要麼都回滾。

Seata Server 的啟動、配置、驗證及使用限制，請閱讀專案文件《分散式事務》，本文只列出材料及分支適用範圍：

- 單體專案 ruoyi-vue-pro：<https://doc.iocoder.cn/distributed-transaction/>
- 微服務專案 yudao-cloud：<https://cloud.iocoder.cn/distributed-transaction/>

## 1. 材料清單

| 檔案 | 說明 | 目標位置 |
| --- | --- | --- |
| `sql/mysql/demo_seata.sql` | 建立 2 個演示庫，各一張示例表 + `undo_log` 表 | 在 MySQL 中執行 |
| `dependencies.xml` | Maven 依賴片段 | `yudao-module-system/pom.xml`（全域性事務入口所在的模組，`yudao-server` 透過已有的模組依賴傳遞獲得） |
| `seata.yaml` | `seata_order`、`seata_account` 資料來源，以及 Seata 客戶端的配置片段 | 合併到 `yudao-server` 的 `application-{profile}.yaml`；`seata: false` 只追加到已經存在的資料來源，沒有 `slave` 時不要複製 `slave` 段 |
| `src/main/java/.../system/seatademo/` | 訂單 DO、Mapper、Service，以及全域性事務入口 `DemoSeataTradeService` | `yudao-module-system/src/main/java` 的同名包 |
| `src/main/java/.../infra/seatademo/` | 帳戶 DO、Mapper、Service | `yudao-module-infra/src/main/java` 的同名包 |

訂單放在 `yudao-module-system`、帳戶放在 `yudao-module-infra`，是因為 `yudao-module-system` 已經依賴 `yudao-module-infra`，可以直接呼叫帳戶 Service；與微服務專案 yudao-cloud 中「`system-server` 發起、`infra-server` 參與」的示例保持一致。

## 2. 分支適用範圍

目前只有 `master-jdk17` 分支提供本目錄的材料；`master`、`master-jdk25` 分支請先從 `master-jdk17` 分支的 `script/seata/` 取得，同步到對應分支後，也可以直接從目前分支取得。

本目錄的材料適用於 `master`（JDK 8 + Spring Boot 2.7.18）、`master-jdk17`（Spring Boot 3.5.15）、`master-jdk25`（Spring Boot 4.1.2）三個分支，接入步驟相同，相容要點如下：

| 要點 | 說明 |
| --- | --- |
| Seata 座標 | 只使用 `org.apache.seata:seata-spring-boot-starter:2.6.0`，它自帶 Dynamic Datasource 4.6.0 需要的 `io.seata` 相容類，不要再引入 `io.seata:*` 座標 |
| Druid | 排除 Seata 傳遞的 druid 1.2.25，繼續使用專案 Druid starter 提供的版本 |
| Jackson 2 | Seata 的 undo_log 序列化需要 `jackson-databind`、`jackson-datatype-jsr310`；`master-jdk25` 的 Spring Boot 4 預設使用 Jackson 3，必須新增，其它分支新增後版本不變 |
| 示例程式碼 | 只使用 Java 8 語法，使用構造方法注入，不引用 `javax`、`jakarta` 包，三個分支無需修改 |

`@GlobalTransactional` 註解的包名是 `org.apache.seata.spring.annotation`。全域性事務入口必須是元件掃描的 `@Service` 等 Bean，Seata 2.6 不會增強 `@Bean` 方法定義的 Bean。
