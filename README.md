<p align="center">
 <img src="https://img.shields.io/badge/Spring%20Boot-4.1.0-blue.svg" alt="Downloads">
 <img src="https://img.shields.io/badge/Vue-3.2-blue.svg" alt="Downloads">
 <img src="https://img.shields.io/github/license/YunaiV/ruoyi-vue-pro" alt="Downloads" />
</p>

**嚴肅宣告：現在、未來都不會有商業版本，所有程式碼全部開源!！**

**「我喜歡寫程式碼，樂此不疲」**  
**「我喜歡做開源，以此為樂」**

我 🐶 在上海艱苦奮鬥，早中晚在 top3 大廠認真搬磚，夜裡為開源做貢獻。

如果這個專案讓你有所收穫，記得 Star 關注哦，這對我是非常不錯的鼓勵與支援。

## 🐶 新手必讀

* 演示地址【Vue3 + element-plus】：<http://dashboard-vue3.yudao.iocoder.cn>
* 演示地址【Vue3 + vben(ant-design-vue)】：<http://dashboard-vben.yudao.iocoder.cn>
* 演示地址【Vue2 + element-ui】：<http://dashboard.yudao.iocoder.cn>
* 啟動文件：<https://doc.iocoder.cn/quick-start/>
* 影片教程：<https://doc.iocoder.cn/video/>

## 🐰 版本說明

| 版本                                                                  | JDK 8 + Spring Boot 2.7                                                   | JDK 17/21 + Spring Boot 3.5                                                           | JDK 25 + Spring Boot 4.x                                                              |
|---------------------------------------------------------------------|---------------------------------------------------------------------------|---------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------|
| 【完整版】[ruoyi-vue-pro](https://gitee.com/zhijiantianya/ruoyi-vue-pro) | [`master`](https://gitee.com/zhijiantianya/ruoyi-vue-pro/tree/master/) 分支 | [`master-jdk17`](https://gitee.com/zhijiantianya/ruoyi-vue-pro/tree/master-jdk17/) 分支 | [`master-jdk25`](https://gitee.com/zhijiantianya/ruoyi-vue-pro/tree/master-jdk25/) 分支 |
| 【精簡版】[yudao-boot-mini](https://gitee.com/yudaocode/yudao-boot-mini) | [`master`](https://gitee.com/yudaocode/yudao-boot-mini/tree/master/) 分支   | [`master-jdk17`](https://gitee.com/yudaocode/yudao-boot-mini/tree/master-jdk17/) 分支   | [`master-jdk25`](https://gitee.com/yudaocode/yudao-boot-mini/tree/master-jdk25/) 分支   |

* 【完整版】：包括系統功能、基礎設施、工作流程、支付系統、資料報表、微信公眾號、商城系統、會員中心、ERP、WMS、CRM、MES、HRM、FMS、PMS、OA 協同辦公、AI Agent 平台（SpringAI）、IoT 物聯網、IM 即時通訊等功能
* 【精簡版】：只包括系統功能、基礎設施功能，不包括工作流程、支付系統、資料報表、微信公眾號、商城系統、會員中心、ERP、WMS、CRM、MES、HRM、FMS、PMS、OA 協同辦公、AI Agent 平台（SpringAI）、IoT 物聯網、IM 即時通訊等功能

可參考 [《遷移文件》](https://doc.iocoder.cn/migrate-module/) ，只需要 5-10 分鐘，即可將【完整版】按需遷移到【精簡版】

## 🐯 平台簡介

**芋道**，以開發者為中心，打造中國第一流的快速開發平台，全部開源，個人與企業可 100% 免費使用。

> 有任何問題，或者想要的功能，可以在 _Issues_ 中提給艿艿。
>
> 😜 給專案點點 Star 吧，這對我們真的很重要！

![架構圖](/.image/common/ruoyi-vue-pro-architecture.png)

* Java 後端：`master` 分支為 JDK 8 + Spring Boot 2.7，`master-jdk17` 分支為 JDK 17/21 + Spring Boot 3.5，`master-jdk25` 分支為 JDK 25 + Spring Boot 4.x
* 管理後台的電腦端：Vue3 提供 `element-plus`、`vben(ant-design-vue)` 兩個版本，Vue2 提供 `element-ui` 版本
* 管理後台的移動端：採用 `uni-app` 方案，一份程式碼多終端適配，同時支援 APP、小程式、H5！
* 後端採用 Spring Boot 多模組架構、MySQL + MyBatis Plus、Redis + Redisson
* 資料庫可使用 MySQL、Oracle、PostgreSQL、SQL Server、MariaDB，以及達夢、人大金倉、瀚高等國產資料庫，詳見 [信創相容與資料庫支援](#-信創相容與資料庫支援)
* 訊息佇列可使用 Event、Redis、RabbitMQ、Kafka、RocketMQ 等
* 許可權認證使用 Spring Security & Token & Redis，支援多終端、多種使用者的認證系統，支援 SSO 單點登入
* 支援載入動態許可權選單，按鈕層級許可權控制，Redis 快取提升效能
* 支援 SaaS 多租戶，可自定義每個租戶的許可權，提供透明化的多租戶底層封裝
* 工作流使用 Flowable，支援動態表單、線上設計流程、會籤 / 或籤、多種任務分配方式
* 高效率開發，使用程式碼產生器可以一鍵生成 Java、Vue 前後端程式碼、SQL 指令碼、介面文件，支援單表、樹表、主子表
* 實時通訊，採用 Spring WebSocket 實現，內建 Token 身份驗證，支援 WebSocket 叢集
* 整合微信小程式、微信公眾號、企業微信、釘釘等三方登陸，整合支付寶、微信等支付與退款
* 整合阿里雲、騰訊雲等簡訊渠道，整合 MinIO、阿里雲、騰訊雲、七牛雲等雲端儲存服務
* 整合報表設計器、大屏設計器，透過拖拽即可生成酷炫的報表與大屏

## 🐲 信創相容與資料庫支援

支援國產作業系統、資料庫和中介軟體，滿足信創環境的部署需要：

| 類別       | 支援                                                  | 說明                                                                                                                                                         |
|----------|-----------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 國產作業系統   | 銀河麒麟、統信 UOS 等 Linux 系統                              | 參考 [《Linux 部署》](https://doc.iocoder.cn/deployment-linux/)，選擇與 CPU 架構匹配的 JDK                                                                              |
| 關係型資料庫   | MySQL、MariaDB、Oracle、PostgreSQL、SQL Server          | 預設使用 MySQL                                                                                                                                                 |
| 國產關係型資料庫 | 達夢 DM、人大金倉 KingbaseES、openGauss、瀚高 HighGo、OceanBase、TiDB、華為 GaussDB、雲和恩墨 MogDB、海量 Vastbase G100、PolarDB、神通 | 參考 [《國產信創資料庫》](https://doc.iocoder.cn/xinchuang-db/) |
| 國產快取     | 東方通 TongRDS、寶蘭德 BES CacheDB                         | 替換 Redis，參考 [《國產信創資料庫》](https://doc.iocoder.cn/xinchuang-db/)                                                               |
| 國產應用伺服器  | 東方通 TongWeb、寶蘭德 BES AppServer                       | 替換 Tomcat，參考 [《東方通伺服器部署》](https://doc.iocoder.cn/deployment-tong/)、[《寶蘭德伺服器部署》](https://doc.iocoder.cn/deployment-bes/) |
| 國產 Web 伺服器 | 東方通 TongHttpServer                                   | 替換 Nginx，提供靜態資源、反向代理，參考 [《東方通伺服器部署》](https://doc.iocoder.cn/deployment-tong/)                                                                       |

* 資料庫指令碼：[`sql`](sql/) 目錄提供 MySQL、Oracle、PostgreSQL、SQL Server、達夢、人大金倉、openGauss、瀚高、OceanBase 的專案初始化指令碼（含 Quartz），優先使用對應目錄；MariaDB、TiDB 直接使用 MySQL 指令碼；GaussDB、MogDB、Vastbase G100 基於 openGauss 指令碼匯入，PolarDB PostgreSQL 版直接使用 PostgreSQL 指令碼；神通需按 [文件](https://doc.iocoder.cn/xinchuang-db/#_9-神通資料庫) 調整 openGauss 專案指令碼（含 Quartz）後匯入
* 其它資料庫、後續表結構變更，可參考 [`sql/tools`](sql/tools/README.md) 的轉換工具及 [《表結構變更（版本升級）》](https://doc.iocoder.cn/sql-update/#_3-資料庫轉換)，轉換後仍需按實際資料庫調整、測試

##  🐳 專案關係

![架構演進](/.image/common/yudao-roadmap.png)

三個專案的功能對比，可見社群共同整理的 [國產開源專案對比](https://www.yuque.com/xiatian-bsgny/lm0ec1/wqf8mn) 表格。

### 後端專案

| 專案                                                              | Star                                                                                                                                                                                                                                                                                             | 簡介                          |
|-----------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------|
| [ruoyi-vue-pro](https://gitee.com/zhijiantianya/ruoyi-vue-pro)  | [![Gitee star](https://gitee.com/zhijiantianya/ruoyi-vue-pro/badge/star.svg?theme=white)](https://gitee.com/zhijiantianya/ruoyi-vue-pro) [![GitHub stars](https://img.shields.io/github/stars/YunaiV/ruoyi-vue-pro.svg?style=social&label=Stars)](https://github.com/YunaiV/ruoyi-vue-pro)       | 基於 Spring Boot 多模組架構        |
| [yudao-cloud](https://gitee.com/zhijiantianya/yudao-cloud)      | [![Gitee star](https://gitee.com/zhijiantianya/yudao-cloud/badge/star.svg?theme=white)](https://gitee.com/zhijiantianya/yudao-cloud) [![GitHub stars](https://img.shields.io/github/stars/YunaiV/yudao-cloud.svg?style=social&label=Stars)](https://github.com/YunaiV/yudao-cloud)               | 基於 Spring Cloud 微服務架構       |
| [Spring-Boot-Labs](https://gitee.com/yudaocode/SpringBoot-Labs) | [![Gitee star](https://gitee.com/yudaocode/SpringBoot-Labs/badge/star.svg?theme=white)](https://gitee.com/zhijiantianya/yudao-cloud) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/SpringBoot-Labs.svg?style=social&label=Stars)](https://github.com/yudaocode/SpringBoot-Labs) | 系統學習 Spring Boot & Cloud 專欄 |

### 前端專案

| 專案                                                                         | Star                                                                                                                                                                                                                                                                                                                     | 簡介                                     |
|----------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------|
| [yudao-ui-admin-vue3](https://gitee.com/yudaocode/yudao-ui-admin-vue3)     | [![Gitee star](https://gitee.com/yudaocode/yudao-ui-admin-vue3/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-ui-admin-vue3) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-ui-admin-vue3.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-ui-admin-vue3)         | 基於 Vue3 + element-plus 實現的管理後台         |
| [yudao-ui-admin-vben](https://gitee.com/yudaocode/yudao-ui-admin-vben)     | [![Gitee star](https://gitee.com/yudaocode/yudao-ui-admin-vben/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-ui-admin-vben) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-ui-admin-vben.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-ui-admin-vben)         | 基於 Vue3 + vben(ant-design-vue) 實現的管理後台 |
| [yudao-mall-uniapp](https://gitee.com/yudaocode/yudao-mall-uniapp)         | [![Gitee star](https://gitee.com/yudaocode/yudao-mall-uniapp/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-mall-uniapp) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-mall-uniapp.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-mall-uniapp)                 | 基於 uni-app 實現的商城小程式                    |
| [yudao-ui-admin-vue2](https://gitee.com/yudaocode/yudao-ui-admin-vue2)     | [![Gitee star](https://gitee.com/yudaocode/yudao-ui-admin-vue2/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-ui-admin-vue2) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-ui-admin-vue2.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-ui-admin-vue2)         | 基於 Vue2 + element-ui 實現的管理後台           |
| [yudao-ui-admin-uniapp](https://gitee.com/yudaocode/yudao-ui-admin-uniapp) | [![Gitee star](https://gitee.com/yudaocode/yudao-ui-admin-uniapp/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-ui-admin-uniapp) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-ui-admin-uniapp.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-ui-admin-uniapp) | 基於 Vue2 + element-ui 實現的管理後台           |
| [yudao-ui-go-view](https://gitee.com/yudaocode/yudao-ui-go-view)           | [![Gitee star](https://gitee.com/yudaocode/yudao-ui-go-view/badge/star.svg?theme=white)](https://gitee.com/yudaocode/yudao-ui-go-view) [![GitHub stars](https://img.shields.io/github/stars/yudaocode/yudao-ui-go-view.svg?style=social&label=Stars)](https://github.com/yudaocode/yudao-ui-go-view)                     | 基於 Vue3 + naive-ui 實現的大屏報表             |

## 😎 開源協議

**為什麼推薦使用本專案？**

① 本專案採用比 Apache 2.0 更寬鬆的 [MIT License](https://gitee.com/zhijiantianya/ruoyi-vue-pro/blob/master/LICENSE) 開源協議，個人與企業可 100% 免費使用，不用保留類作者、Copyright 資訊。

② 程式碼全部開源，不會像其他專案一樣，只開源部分程式碼，讓你無法瞭解整個專案的架構設計。[國產開源專案對比](https://www.yuque.com/xiatian-bsgny/lm0ec1/wqf8mn)

![開源專案對比](/.image/common/project-vs.png)

③ 程式碼整潔、架構整潔，遵循《阿里巴巴 Java 開發手冊》規範，程式碼註解詳細，113770 行 Java 程式碼，42462 行程式碼註解。

## 🤝 專案外包

我們也是接外包滴，如果你有專案想要外包，可以微信聯絡【**Aix9975**】。

團隊包含專業的專案經理、架構師、前端工程師、後端工程師、測試工程師、運維工程師，可以提供全流程的外包服務。

專案可以是商城、SCRM 系統、OA 系統、物流系統、ERP 系統、HRM 人力資源系統、FMS 財務系統、PMS 專案管理系統、CMS 系統、HIS 系統、支付系統、IM 即時通訊、微信公眾號、微信小程式等等。

## 🐼 內建功能

系統內建多種多種業務功能，可以用於快速你的業務系統：

![功能分層](/.image/common/ruoyi-vue-pro-biz.png)

* 通用模組（必選）：系統功能、基礎設施
* 通用模組（可選）：工作流程、支付系統、資料報表、會員中心
* 業務系統（按需）：Mall 電子商城、ERP 企業資源計劃系統、WMS 倉庫管理系統、CRM 客戶關係管理、CMS 內容管理系統、MES 執行製造系統、HRM 人力資源管理、FMS 財務管理、PMS 專案管理、OA 辦公自動化、AI Agent 平台（SpringAI）、IoT 物聯網系統、IM 即時通訊系統、Mobile 手機移動端、Report 資料大屏

> 友情提示：本專案基於 RuoYi-Vue 修改，**重構最佳化**後端的程式碼，**美化**前端的介面。
>
> * 額外新增的功能，我們使用 🚀 標記。
> * 重新實現的功能，我們使用 ⭐️ 標記。

🙂 所有功能，都透過 **單元測試** 保證高質量。

### 系統功能

|     | 功能    | 描述                              |
|-----|-------|---------------------------------|
|     | 使用者管理  | 使用者是系統操作者，該功能主要完成系統使用者配置          |
| ⭐️  | 線上使用者  | 目前系統中活躍使用者狀態監控，支援手動踢下線           |
|     | 角色管理  | 角色選單許可權分配、設定角色按機構進行資料範圍許可權劃分      |
|     | 選單管理  | 配置系統選單、操作許可權、按鈕許可權標識等，本地快取提供效能    |
|     | 部門管理  | 配置系統組織機構（公司、部門、小組），樹結構展現支援資料許可權  |
|     | 崗位管理  | 配置系統使用者所屬擔任職務                    |
| 🚀  | 租戶管理  | 配置系統租戶，支援 SaaS 場景下的多租戶功能        |
| 🚀  | 租戶套餐  | 配置租戶套餐，自定每個租戶的選單、操作、按鈕的許可權       |
|     | 字典管理  | 對系統中經常使用的一些較為固定的資料進行維護          |
| 🚀  | 簡訊管理  | 簡訊渠道、簡訊範本、簡訊日誌，對接阿里雲、騰訊雲等主流簡訊平台 |
| 🚀  | 郵件管理  | 信箱帳號、郵件範本、郵件傳送日誌，支援所有郵件平台       |
| 🚀  | 站內信   | 系統內的訊息通知，提供站內信範本、站內信訊息          |
| 🚀  | 操作日誌  | 系統正常操作日誌記錄和查詢，整合 Swagger 生成日誌內容 |
| ⭐️  | 登入日誌  | 系統登入日誌記錄查詢，包含登入異常               |
| 🚀  | 錯誤碼管理 | 系統所有錯誤碼的管理，可線上修改錯誤提示，無需重啟服務     |
|     | 通知公告  | 系統通知公告資訊釋出維護                    |
| 🚀  | 敏感詞   | 配置系統敏感詞，支援標籤分組                  |
| 🚀  | 應用管理  | 管理 SSO 單點登入的應用，支援多種 OAuth2 授權方式 |
| 🚀  | 地區管理  | 展示省份、城市、區鎮等城市資訊，支援 IP 對應城市      |

![功能圖](/.image/common/system-feature.png)

### 基礎設施

|     | 功能        | 描述                                           |
|-----|-----------|----------------------------------------------|
| 🚀  | 程式碼產生      | 前後端程式碼的生成（Java、Vue、SQL、單元測試），支援 CRUD 下載       |
| 🚀  | 系統介面      | 基於 Swagger 自動生成相關的 RESTful API 介面文件          |
| 🚀  | 資料庫文件     | 基於 Screw 自動生成資料庫文件，支援匯出 Word、HTML、MD 格式      |
|     | 表單建構      | 拖動表單元素生成相應的 HTML 程式碼，支援匯出 JSON、Vue 檔案         |
| 🚀  | 參數設定      | 對系統動態配置常用引數，支援 SpringBoot 載入                 |
| ⭐️  | 排程任務      | 線上（新增、修改、刪除)任務排程包含執行結果日誌                     |
| 🚀  | 檔案服務      | 支援將檔案儲存到 S3（MinIO、阿里雲、騰訊雲、七牛雲）、本地、FTP、資料庫等   |
| 🚀  | WebSocket | 提供 WebSocket 接入示例，支援一對一、一對多傳送方式              |
| 🚀  | API 日誌    | 包括 RESTful API 存取日誌、異常日誌兩部分，方便排查 API 相關的問題   |
|     | MySQL 監控  | 監視目前系統資料庫連線池狀態，可進行分析SQL找出系統效能瓶頸              |
|     | Redis 監控  | 監控 Redis 資料庫的使用情況，使用的 Redis Key 管理           |
| 🚀  | 訊息佇列      | 基於 Redis 實現訊息佇列，Stream 提供叢集消費，Pub/Sub 提供廣播消費 |
| 🚀  | Java 監控   | 基於 Spring Boot Admin 實現 Java 應用的監控           |
| 🚀  | 鏈路追蹤      | 接入 SkyWalking 元件，實現鏈路追蹤                      |
| 🚀  | 日誌中心      | 接入 SkyWalking 元件，實現日誌中心                      |
| 🚀  | 服務保障      | 基於 Redis 實現分散式鎖、冪等、限流功能，滿足高併發場景              |
| 🚀  | 日誌服務      | 輕量級日誌中心，檢視遠端伺服器的日誌                           |
| 🚀  | 單元測試      | 基於 JUnit + Mockito 實現單元測試，保證功能的正確性、程式碼的質量等    |

![功能圖](/.image/common/infra-feature.png)

### 工作流程

![功能圖](/.image/common/bpm-feature.png)

基於 Flowable 構建，可支援信創（國產）資料庫，滿足中國特色流程操作：

| BPMN 設計器                     | 釘釘/飛書設計器                       |
|------------------------------|--------------------------------|
| ![](/.image/工作流设计器-bpmn.jpg) | ![](/.image/工作流设计器-simple.jpg) |

> 歷經頭部企業生產驗證，工作流引擎須標配仿釘釘/飛書 + BPMN 雙設計器！！！
>
> 前者支援輕量配置簡單流程，後者實現複雜場景深度編排

| 功能列表       | 功能描述                                                                                | 是否完成 |
|------------|-------------------------------------------------------------------------------------|------|
| SIMPLE 設計器 | 仿釘釘/飛書設計器，支援拖拽搭建表單流程，10 分鐘快速完成審批流程配置                                                | ✅    |
| BPMN 設計器   | 基於 BPMN 標準開發，適配複雜業務場景，滿足多層級審批及流程自動化需求                                               | ✅    |
| 會籤         | 同一個審批節點設定多個人（如 A、B、C 三人，三人會同時收到待辦任務），需全部同意之後，審批才可到下一審批節點                            | ✅    |
| 或籤         | 同一個審批節點設定多個人，任意一個人處理後，就能進入下一個節點                                                     | ✅    |
| 依次審批       | （順序會籤）同一個審批節點設定多個人（如 A、B、C 三人），三人按順序依次收到待辦，即 A 先審批，A 提交後 B 才能審批，需全部同意之後，審批才可到下一審批節點 | ✅    |
| 抄送         | 將審批結果通知給抄送人，同一個審批預設排重，不重複抄送給同一人                                                     | ✅    |
| 駁回         | （退回）將審批重設傳送給某節點，重新審批。可駁回至發起人、上一節點、任意節點                                              | ✅    |
| 轉辦         | A 轉給其 B 審批，B 審批後，進入下一節點                                                             | ✅    |
| 委派         | A 轉給其 B 審批，B 審批後，轉給 A，A 繼續審批後進入下一節點                                                 | ✅    |
| 加簽         | 允許目前審批人根據需要，自行增加目前節點的審批人，支援向前、向後加簽                                                  | ✅    |
| 減籤         | （取消加簽）在目前審批人操作之前，減少審批人                                                              | ✅    |
| 撤銷         | （取消流程）流程發起人，可以對流程進行撤銷處理                                                             | ✅    |
| 終止         | 系統管理員，在任意節點終止流程例項                                                                   | ✅    |
| 表單許可權       | 支援拖拉拽配置表單，每個審批節點可配置只讀、編輯、隱藏許可權                                                       | ✅    |
| 超時審批       | 配置超時審批時間，超時後自動觸發審批透過、不透過、駁回等操作                                                      | ✅    |
| 自動提醒       | 配置提醒時間，到達時間後自動觸發簡訊、信箱、站內信等通知提醒，支援自定義重複提醒頻次                                          | ✅    |
| 父子流程       | 主流程設定子流程節點，子流程節點會自動觸發子流程。子流程結束後，主流程才會執行（繼續往下下執行），支援同步子流程、非同步子流程                      | ✅    |
| 條件分支       | （排它分支）用於在流程中實現決策，即根據條件選擇一個分支執行                                                      | ✅    |
| 並行分支       | 允許將流程分成多條分支，不進行條件判斷，所有分支都會執行                                                        | ✅    |
| 包容分支       | （條件分支 + 並行分支的結合體）允許基於條件選擇多條分支執行，但如果沒有任何一個分支滿足條件，則可以選擇預設分支                           | ✅    |
| 路由分支       | 根據條件選擇一個分支執行（重定向到指定配置節點），也可以選擇預設分支執行（繼續往下執行）                                        | ✅    |
| 觸發節點       | 執行到該節點，觸發 HTTP 請求、HTTP 回撥、更新資料、刪除資料等                                                | ✅    |
| 延遲節點       | 執行到該節點，審批等待一段時間再執行，支援固定時長、固定日期等                                                     | ✅    |
| 拓展設定       | 流程前置/後置通知，節點（任務）前置、後置通知，流程報表，自動審批去重，自定流程編號、標題、摘要，流程報表等                              | ✅    |

### 支付系統

|     | 功能   | 描述                        |
|-----|------|---------------------------|
| 🚀  | 應用資訊 | 配置商戶的應用資訊，對接支付寶、微信等多個支付渠道 |
| 🚀  | 支付訂單 | 檢視使用者發起的支付寶、微信等的【支付】訂單     |
| 🚀  | 退款訂單 | 檢視使用者發起的支付寶、微信等的【退款】訂單     |
| 🚀  | 回撥通知 | 檢視支付回撥業務的【支付】【退款】的通知結果    |
| 🚀  | 接入示例 | 提供接入支付系統的【支付】【退款】的功能實戰    |

### 資料報表

|     | 功能    | 描述                 |
|-----|-------|--------------------|
| 🚀  | 報表設計器 | 支援資料報表、圖形報表、列印設計等  |
| 🚀  | 大屏設計器 | 拖拽生成資料大屏，內建幾十種圖表元件 |

### 微信公眾號

|    | 功能     | 描述                            |
|----|--------|-------------------------------|
| 🚀 | 帳號管理   | 配置接入的微信公眾號，可支援多個公眾號           |
| 🚀 | 資料統計   | 統計公眾號的使用者增減、累計使用者、訊息概況、介面分析等資料  |
| 🚀 | 粉絲管理   | 檢視已關注、取關的粉絲列表，可對粉絲進行同步、打標籤等操作 |
| 🚀 | 訊息管理   | 檢視粉絲髮送的訊息列表，可主動回覆粉絲訊息         |
| 🚀 | 範本訊息   | 配置和傳送範本訊息，用於向粉絲推送通知類訊息        |
| 🚀 | 自動回覆   | 自動回覆粉絲髮送的訊息，支援關注回覆、訊息回覆、關鍵字回覆 |
| 🚀 | 標籤管理   | 對公眾號的標籤進行建立、查詢、修改、刪除等操作       |
| 🚀 | 選單管理   | 自定義公眾號的選單，也可以從公眾號同步選單         |
| 🚀 | 素材管理   | 管理公眾號的圖片、語音、影片等素材，支援線上播放語音、影片 |
| 🚀 | 圖文草稿箱  | 新增常用的圖文素材到草稿箱，可釋出到公眾號         |
| 🚀 | 圖文發表記錄 | 檢視已釋出成功的圖文素材，支援刪除操作           |

### 商城系統

演示地址：<https://doc.iocoder.cn/mall-preview/>

![功能圖](/.image/common/mall-feature.png)

![功能圖](/.image/common/mall-preview.png)

### 會員中心

|     | 功能   | 描述                               |
|-----|------|----------------------------------|
| 🚀  | 會員管理 | 會員是 C 端的消費者，該功能用於會員的搜尋與管理        |
| 🚀  | 會員標籤 | 對會員的標籤進行建立、查詢、修改、刪除等操作           |
| 🚀  | 會員等級 | 對會員的等級、成長值進行管理，可用於訂單折扣等會員權益      |
| 🚀  | 會員分組 | 對會員進行分組，用於使用者畫像、內容推送等運營手段         |
| 🚀  | 積分簽到 | 回饋給簽到、消費等行為的積分，會員可訂單抵現、積分兌換等途徑消耗 |

### ERP 系統

演示地址：<https://doc.iocoder.cn/erp-preview/>

![功能圖](/.image/common/erp-feature.png)

### WMS 系統

演示地址：<https://doc.iocoder.cn/wms-preview/>

![功能圖](/.image/common/wms-feature.png)

![功能圖](/.image/common/wms-preview.png)

### CRM 系統

演示地址：<https://doc.iocoder.cn/crm-preview/>

![功能圖](/.image/common/crm-feature.png)

### MES 系統

演示地址：<https://doc.iocoder.cn/mes-preview/>

![功能圖](/.image/common/mes-feature.png)

![功能圖](/.image/common/mes-preview.png)

### HRM 人力資源管理系統

演示地址：<https://doc.iocoder.cn/hrm-preview/>

![功能圖](/.image/common/hrm-feature.png)

![預覽圖](/.image/common/hrm-preview.png)

### FMS 財務管理系統

演示地址：<https://doc.iocoder.cn/fms-preview/>

![功能圖](/.image/common/fms-feature.png)

![預覽圖](/.image/common/fms-preview.png)

### PMS 專案管理系統

演示地址：<https://doc.iocoder.cn/pms-preview/>

![功能圖](/.image/common/pms-feature.png)

![預覽圖](/.image/common/pms-preview.png)

### OA 協同辦公

演示地址：<https://doc.iocoder.cn/oa-preview/>

![功能圖](/.image/common/oa-feature.png)

![預覽圖](/.image/common/oa-preview.png)

### AI Agent 平台（SpringAI）

* Agent 支援智慧體配置、會話、記憶、知識庫、Skills、MCP、工作流和用量分析。
* AI 創作支援圖片、影片、短劇、音樂、寫作、思維導圖、PPT、語音和識別。

演示地址：<https://doc.iocoder.cn/ai-preview/>

![功能圖](/.image/common/ai-feature.png)

![功能圖](/.image/common/ai-preview.gif)

### IoT 物聯網

演示地址：<https://doc.iocoder.cn/iot/build>

![功能圖](/.image/common/iot-feature.png)

![預覽圖](/.image/common/iot-preview.png)

### IM 即時通訊

演示地址（Boot）：<https://doc.iocoder.cn/im-preview/>

演示地址（Vue3 + Element Plus）：<http://dashboard-vue3.yudao.iocoder.cn>


![功能圖](/.image/common/im-feature.png)

| 聊天介面 | 聊天管理 |
| --- | --- |
| ![聊天介面](/.image/common/im-preview-home.png) | ![聊天管理](/.image/common/im-preview-manager.png) |

## 🐨 技術棧

### 模組

| 專案                    | 說明                 |
|-----------------------|--------------------|
| `yudao-dependencies`  | Maven 依賴版本管理       |
| `yudao-framework`     | Java 框架拓展          |
| `yudao-server`        | 管理後台 + 使用者 APP 的服務端 |
| `yudao-module-system` | 系統功能的 Module 模組    |
| `yudao-module-infra`  | 基礎設施的 Module 模組    |
| `yudao-module-bpm`    | 工作流程的 Module 模組    |
| `yudao-module-pay`    | 支付系統的 Module 模組    |
| `yudao-module-report` | 大屏報表 Module 模組     |
| `yudao-module-mp`     | 微信公眾號的 Module 模組   |
| `yudao-module-mall`   | 商城系統的 Module 模組    |
| `yudao-module-member` | 會員中心的 Module 模組    |
| `yudao-module-erp`    | ERP 系統的 Module 模組  |
| `yudao-module-wms`    | WMS 系統的 Module 模組  |
| `yudao-module-crm`    | CRM 系統的 Module 模組  |
| `yudao-module-mes`    | MES 系統的 Module 模組  |
| `yudao-module-hrm`    | HRM 人力資源管理的 Module 模組 |
| `yudao-module-fms`    | FMS 財務管理的 Module 模組 |
| `yudao-module-pms`    | PMS 專案管理的 Module 模組 |
| `yudao-module-oa`     | OA 協同辦公的 Module 模組 |
| `yudao-module-ai1-springai`     | AI Agent 的 Module 模組（SpringAI）  |
| `yudao-module-iot`    | IoT 物聯網的 Module 模組 |
| `yudao-module-im`     | IM 即時通訊的 Module 模組 |

### 框架

| 框架                                                                                          | 說明               | 版本             | 學習指南                                                           |
|---------------------------------------------------------------------------------------------|------------------|----------------|----------------------------------------------------------------|
| [Spring Boot](https://spring.io/projects/spring-boot)                                       | 應用開發框架           | 4.1.0          | [文件](https://github.com/YunaiV/SpringBoot-Labs)                |
| [MySQL](https://www.mysql.com/cn/)                                                          | 資料庫伺服器           | 5.7 / 8.0+     |                                                                |
| [Druid](https://github.com/alibaba/druid)                                                   | JDBC 連線池、監控元件    | 1.2.28         | [文件](http://www.iocoder.cn/Spring-Boot/datasource-pool/?yudao) |
| [MyBatis Plus](https://mp.baomidou.com/)                                                    | MyBatis 增強工具包    | 3.5.16         | [文件](http://www.iocoder.cn/Spring-Boot/MyBatis/?yudao)         |
| [Dynamic Datasource](https://dynamic-datasource.com/)                                       | 動態資料來源            | 4.5.0          | [文件](http://www.iocoder.cn/Spring-Boot/datasource-pool/?yudao) |
| [Redis](https://redis.io/)                                                                  | key-value 資料庫    | 5.0 / 6.0 /7.0 |                                                                |
| [Redisson](https://github.com/redisson/redisson)                                            | Redis 客戶端        | 4.6.1          | [文件](http://www.iocoder.cn/Spring-Boot/Redis/?yudao)           |
| [Spring MVC](https://github.com/spring-projects/spring-framework/tree/master/spring-webmvc) | MVC 框架           | 7.0.8          | [文件](http://www.iocoder.cn/SpringMVC/MVC/?yudao)               |
| [Spring Security](https://github.com/spring-projects/spring-security)                       | Spring 安全框架      | 7.1.0          | [文件](http://www.iocoder.cn/Spring-Boot/Spring-Security/?yudao) |
| [Hibernate Validator](https://github.com/hibernate/hibernate-validator)                     | 引數驗證元件           | 9.1.0          | [文件](http://www.iocoder.cn/Spring-Boot/Validation/?yudao)      |
| [Flowable](https://github.com/flowable/flowable-engine)                                     | 工作流引擎            | 8.0.0          | [文件](https://doc.iocoder.cn/bpm/)                              |
| [Quartz](https://github.com/quartz-scheduler)                                               | 任務排程元件           | 2.5.2          | [文件](http://www.iocoder.cn/Spring-Boot/Job/?yudao)             |
| [Springdoc](https://springdoc.org/)                                                         | Swagger 文件       | 3.0.3          | [文件](http://www.iocoder.cn/Spring-Boot/Swagger/?yudao)         |
| [SkyWalking](https://skywalking.apache.org/)                                                | 分散式應用追蹤系統        | 9.6.0          | [文件](http://www.iocoder.cn/Spring-Boot/SkyWalking/?yudao)      |
| [Spring Boot Admin](https://github.com/codecentric/spring-boot-admin)                       | Spring Boot 監控平台 | 4.0.4          | [文件](http://www.iocoder.cn/Spring-Boot/Admin/?yudao)           |
| [Jackson](https://github.com/FasterXML/jackson)                                             | JSON 工具庫         | 3.1.4          |                                                                |
| [MapStruct](https://mapstruct.org/)                                                         | Java Bean 轉換     | 1.6.3          | [文件](http://www.iocoder.cn/Spring-Boot/MapStruct/?yudao)       |
| [Lombok](https://projectlombok.org/)                                                        | 消除冗長的 Java 程式碼    | 1.18.46        | [文件](http://www.iocoder.cn/Spring-Boot/Lombok/?yudao)          |
| [JUnit](https://junit.org/junit5/)                                                          | Java 單元測試框架      | 6.0.3          | -                                                              |
| [Mockito](https://github.com/mockito/mockito)                                               | Java Mock 框架     | 5.23.0         | -                                                              |

## 🐷 演示圖

### 系統功能

| 模組       | biu                         | biu                       | biu                       |
|----------|-----------------------------|---------------------------|---------------------------|
| 登入 & 首頁  | ![登入](/.image/登录.jpg)       | ![首頁](/.image/首页.jpg)     | ![個人中心](/.image/个人中心.jpg) |
| 使用者 & 應用  | ![使用者管理](/.image/用户管理.jpg)   | ![權杖管理](/.image/令牌管理.jpg) | ![應用管理](/.image/应用管理.jpg) |
| 租戶 & 套餐  | ![租戶管理](/.image/租户管理.jpg)   | ![租戶套餐](/.image/租户套餐.png) | -                         |
| 部門 & 崗位  | ![部門管理](/.image/部门管理.jpg)   | ![崗位管理](/.image/岗位管理.jpg) | -                         |
| 選單 & 角色  | ![選單管理](/.image/菜单管理.jpg)   | ![角色管理](/.image/角色管理.jpg) | -                         |
| 審計日誌     | ![操作日誌](/.image/操作日志.jpg)   | ![登入日誌](/.image/登录日志.jpg) | -                         |
| 簡訊       | ![簡訊渠道](/.image/短信渠道.jpg)   | ![簡訊範本](/.image/短信模板.jpg) | ![簡訊日誌](/.image/短信日志.jpg) |
| 字典 & 敏感詞 | ![字典型別](/.image/字典类型.jpg)   | ![字典資料](/.image/字典数据.jpg) | ![敏感詞](/.image/敏感词.jpg)   |
| 錯誤碼 & 通知 | ![錯誤碼管理](/.image/错误码管理.jpg) | ![通知公告](/.image/通知公告.jpg) | -                         |

### 工作流程

| 模組      | biu                             | biu                             | biu                             |
|---------|---------------------------------|---------------------------------|---------------------------------|
| 流程模型    | ![流程模型-列表](/.image/流程模型-列表.jpg) | ![流程模型-設計](/.image/流程模型-设计.jpg) | ![流程模型-定義](/.image/流程模型-定义.jpg) |
| 表單 & 分組 | ![流程表單](/.image/流程表单.jpg)       | ![使用者分組](/.image/用户分组.jpg)       | -                               |
| 我的流程    | ![我的流程-列表](/.image/我的流程-列表.jpg) | ![我的流程-發起](/.image/我的流程-发起.jpg) | ![我的流程-詳情](/.image/我的流程-详情.jpg) |
| 待辦 & 已辦 | ![任務列表-審批](/.image/任务列表-审批.jpg) | ![任務列表-待辦](/.image/任务列表-待办.jpg) | ![任務列表-已辦](/.image/任务列表-已办.jpg) |
| OA 請假   | ![OA請假-列表](/.image/OA请假-列表.jpg) | ![OA請假-發起](/.image/OA请假-发起.jpg) | ![OA請假-詳情](/.image/OA请假-详情.jpg) |

### 基礎設施

| 模組            | biu                           | biu                         | biu                       |
|---------------|-------------------------------|-----------------------------|---------------------------|
| 程式碼產生          | ![程式碼產生](/.image/代码生成.jpg)     | ![生成效果](/.image/生成效果.jpg)   | -                         |
| 文件            | ![系統介面](/.image/系统接口.jpg)     | ![資料庫文件](/.image/数据库文档.jpg) | -                         |
| 檔案 & 配置       | ![檔案設定](/.image/文件配置.jpg)     | ![檔案管理](/.image/文件管理2.jpg)  | ![參數設定](/.image/配置管理.jpg) |
| 排程任務          | ![排程任務](/.image/定时任务.jpg)     | ![任務日誌](/.image/任务日志.jpg)   | -                         |
| API 日誌        | ![存取日誌](/.image/访问日志.jpg)     | ![錯誤日誌](/.image/错误日志.jpg)   | -                         |
| MySQL & Redis | ![MySQL](/.image/MySQL.jpg)   | ![Redis](/.image/Redis.jpg) | -                         |
| 監控平台          | ![Java監控](/.image/Java监控.jpg) | ![鏈路追蹤](/.image/链路追踪.jpg)   | ![日誌中心](/.image/日志中心.jpg) |

### 支付系統

| 模組      | biu                       | biu                             | biu                             |
|---------|---------------------------|---------------------------------|---------------------------------|
| 商家 & 應用 | ![商戶資訊](/.image/商户信息.jpg) | ![應用資訊-列表](/.image/应用信息-列表.jpg) | ![應用資訊-編輯](/.image/应用信息-编辑.jpg) |
| 支付 & 退款 | ![支付訂單](/.image/支付订单.jpg) | ![退款訂單](/.image/退款订单.jpg)       | ---                             |
### 資料報表

| 模組    | biu                             | biu                             | biu                                   |
|-------|---------------------------------|---------------------------------|---------------------------------------|
| 報表設計器 | ![資料報表](/.image/报表设计器-数据报表.jpg) | ![圖形報表](/.image/报表设计器-图形报表.jpg) | ![報表設計器-列印設計](/.image/报表设计器-打印设计.jpg) |
| 大屏設計器 | ![大屏列表](/.image/大屏设计器-列表.jpg)   | ![大屏預覽](/.image/大屏设计器-预览.jpg)   | ![大屏編輯](/.image/大屏设计器-编辑.jpg)         |

### 移動端（管理後台）

| biu                              | biu                              | biu                              |
|----------------------------------|----------------------------------|----------------------------------|
| ![](/.image/admin-uniapp/01.png) | ![](/.image/admin-uniapp/02.png) | ![](/.image/admin-uniapp/03.png) |
| ![](/.image/admin-uniapp/04.png) | ![](/.image/admin-uniapp/05.png) | ![](/.image/admin-uniapp/06.png) |
| ![](/.image/admin-uniapp/07.png) | ![](/.image/admin-uniapp/08.png) | ![](/.image/admin-uniapp/09.png) |

目前已經實現登入、我的、工作台、編輯資料、頭像修改、密碼修改、常見問題、關於我們等基礎功能。
