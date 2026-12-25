# 限流熔斷（可選接入）

基於 [Sentinel](https://sentinelguard.io/zh-cn/docs/introduction.html) 1.8.10 的可選接入材料，演示介面（資源）層級的限流、熔斷。專案預設**不啟用**：本目錄不是 Maven 模組，不參與預設構建，主工程的依賴、配置、業務程式碼都不受影響。

專案的 `yudao-spring-boot-starter-protection` 元件本身**不包含** Sentinel，它提供的是基於 Redis（Redisson）的 `@RateLimiter` 請求限流、`@Idempotent` 冪等、Lock4j 分散式鎖，接入本材料後保持不變，可以和 Sentinel 同時使用。

接入後，只有新增了 `@SentinelResource` 註解、並且配置了規則的資源，才會被限流、熔斷，其它介面不受影響。示例的規則從 classpath 中的 JSON 檔案載入，只儲存在 JVM 記憶體中；單機閾值，多個例項不共享計數。

接入步驟、驗證方式及使用限制，請閱讀專案文件《限流熔斷》，本文只列出材料及分支適用範圍：

- 單體專案 ruoyi-vue-pro：<https://doc.iocoder.cn/server-protection/>
- 微服務專案 yudao-cloud：<https://cloud.iocoder.cn/server-protection/>

## 1. 材料清單

| 檔案 | 說明 | 目標位置 |
| --- | --- | --- |
| `dependencies.xml` | Maven 依賴片段：第 1 段 Sentinel 核心及註解切面（必須），第 2 段與 Dashboard 通訊的模組（可選） | `yudao-module-infra/pom.xml` |
| `src/main/resources/sentinel/demo-flow-rules.json` | 限流規則：資源 `demo-sentinel-flow`，QPS 2 | `yudao-module-infra/src/main/resources/sentinel/` |
| `src/main/resources/sentinel/demo-degrade-rules.json` | 熔斷規則：資源 `demo-sentinel-degrade`，慢呼叫比例 | `yudao-module-infra/src/main/resources/sentinel/` |
| `src/main/java/.../infra/sentineldemo/DemoSentinelConfiguration.java` | 註冊 `SentinelResourceAspect` 切面，啟動時載入上面兩個規則檔案 | `yudao-module-infra/src/main/java` 的同名包 |
| `src/main/java/.../infra/sentineldemo/controller/admin/DemoSentinelController.java` | 示例介面 `/admin-api/infra/sentinel-demo/flow`、`/admin-api/infra/sentinel-demo/degrade`，及被阻斷時的 `blockHandler` | `yudao-module-infra/src/main/java` 的同名包 |

示例的包名在 `yudao.info.base-package`（`cn.iocoder.yudao`）下，才能被 Spring 掃描到；Controller 放在 `controller.admin` 子包下，才會新增 `/admin-api` 字首。規則 JSON 是嚴格的 JSON，不能包含註解，欄位說明見專案文件。

## 2. 分支適用範圍

目前只有 `master-jdk17` 分支提供本目錄的材料；`master`、`master-jdk25` 分支請先從 `master-jdk17` 分支的 `script/sentinel/` 取得，同步到對應分支後，也可以直接從目前分支取得。

本目錄的材料按 `master`（JDK 8 + Spring Boot 2.7.18）、`master-jdk17`（Spring Boot 3.5.15）、`master-jdk25`（Spring Boot 4.1.2）三個分支的 API 編寫，接入步驟相同，相容要點如下：

| 要點 | 說明 |
| --- | --- |
| Sentinel 座標 | 顯式指定 `com.alibaba.csp:*:1.8.10`，三個依賴的版本保持一致。單體專案沒有 Spring Cloud Alibaba 的 BOM，不要為了 Sentinel 引入 Spring Cloud 相關的 BOM 或 starter |
| JDK 8 | Sentinel 1.8.10 的常規類按 Java 8 位元組碼釋出（僅 `module-info.class` 面向 Java 9+），`master` 分支可以使用 |
| AOP | `@SentinelResource` 依賴 Spring AOP，專案的 Security 元件已經引入（`master`、`master-jdk17` 是 `spring-boot-starter-aop`，`master-jdk25` 是 `spring-boot-starter-aspectj`），不需要額外新增 |
| 示例程式碼 | 只使用 Java 8 語法，不引用 `javax`、`jakarta` 包；規則透過專案的 `JsonUtils` 解析，不區分 Jackson 2、Jackson 3，三個分支無需修改 |
| Web 適配模組 | 示例沒有使用自動統計所有 URL 的 Web 適配模組：它在 `master` 分支是 `sentinel-spring-webmvc-adapter`（`javax`），`master-jdk17` 分支是 `sentinel-spring-webmvc-v6x-adapter`（`jakarta`），兩者的包名、`BlockExceptionHandler` 方法簽名都不同，需要按分支自行接入 |
| `master-jdk25` | Sentinel 官方沒有宣告對 Spring Boot 4、Spring Framework 7 的適配，接入後以實際的啟動、請求驗證為準 |
