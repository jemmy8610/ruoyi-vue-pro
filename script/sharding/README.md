# 分庫分表（可選接入）

基於 [Apache ShardingSphere-JDBC](https://shardingsphere.apache.org/) 5.5.3 的可選接入材料。專案預設**不啟用**：本目錄不是 Maven 模組，不參與預設構建，主工程的依賴、配置、業務表都不受影響。

接入後，`master` 主庫保持不變，只有 `@DS("sharding")` 的程式碼，才透過 ShardingSphereDriver 訪問 2 庫 × 2 表的示例邏輯表 `demo_sharding_order`。

安裝、配置、啟動驗證及使用限制，請閱讀專案文件《分庫分表》，本文只列出材料及分支適用範圍：

- 單體專案 ruoyi-vue-pro：<https://doc.iocoder.cn/sharding/>
- 微服務專案 yudao-cloud：<https://cloud.iocoder.cn/sharding/>

## 1. 材料清單

| 檔案 | 說明 | 單體專案的目標位置 | 微服務專案的目標位置 |
| --- | --- | --- | --- |
| `sql/mysql/demo_sharding_order.sql` | 建立 2 個物理庫、4 張物理表 | 在 MySQL 中執行 | 在 MySQL 中執行 |
| `dependencies.xml` | Maven 依賴片段 | `yudao-server/pom.xml` | 服務的 `pom.xml`，例如 `yudao-module-infra-server/pom.xml` |
| `dynamic-datasource.yaml` | `sharding` 資料來源設定片段 | `yudao-server` 的 `application-{profile}.yaml` | 服務的 `application-{profile}.yaml` 或 Nacos 配置 |
| `src/main/resources/sharding/sharding.yaml` | ShardingSphere 分片規則 | `yudao-module-infra/src/main/resources` | `yudao-module-infra-server/src/main/resources` |
| `src/main/java/.../shardingdemo/` | 示例 DO、Mapper、Service | `yudao-module-infra/src/main/java` | `yudao-module-infra-server/src/main/java` |

## 2. 分支適用範圍

本目錄維護在 `master-jdk17` 分支，`master`、`master-jdk25` 分支透過正常的分支同步獲得同一份材料，三個分支的接入步驟相同。按各分支 Spring Boot BOM 管理的依賴版本，接入時的差異如下：

| 分支 | JDK | Spring Boot | 差異 |
| --- | --- | --- | --- |
| `master` | 8 | 2.7.18 | 新增 `dependencies.xml` 第 2 段的 SnakeYAML 1.33；不能單獨升級到 2.x，原因見該檔案的註解 |
| `master-jdk17` | 17 | 3.5.15 | 新增 `dependencies.xml` 第 3 段的 SnakeYAML 2.7 |
| `master-jdk25` | 25 | 4.1.2 | 新增 `dependencies.xml` 第 3 段的 SnakeYAML 2.7 |

`dependencies.xml` 的第 2、3 段 SnakeYAML 只能按分支選擇其一，不能同時新增。

示例 Java 程式碼只依賴專案已有的 MyBatis Plus、Dynamic Datasource 和多租戶元件，不直接引用 ShardingSphere 的類，三個分支無需修改。
