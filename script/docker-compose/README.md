# Docker Compose 部署（單體版）

目標：用 Docker Compose V2 快速搭建一套可登入的體驗環境，瞭解各元件之間的依賴關係。

包含：`yudao-server` 後端、前端 Nginx、MySQL、Redis。僅用於入門體驗與測試，不是生產高可用方案。

## 檔案列表

```text
script/docker-compose
├── README.md
├── docker-compose.yml       <-- 編排檔案，相對路徑均相對於本目錄
├── .env.example             <-- 環境變數示例，複製為 .env 後修改
├── .gitignore               <-- 忽略 .env、web/dist/
├── nginx
│   └── default.conf         <-- 靜態資源、history 回退、/admin-api、/app-api、/infra/ws 反向代理
└── web
    └── dist                 <-- 需自行放入前端打包產物（不隨倉庫提供）
```

| 服務 | 映象 | 說明 |
| --- | --- | --- |
| `mysql` | `mysql:8.4` | 首次啟動依序匯入 `sql/mysql/ruoyi-vue-pro.sql`、`quartz.sql`、`member.sql`、`report.sql`、`orderfood.sql`、`jimureport.sql`（選用示範資料見 `orderfood-demo.sql`），資料卷 `yudao-boot_mysql-data` |
| `redis` | `redis:7.4-alpine` | 開啟密碼與 AOF，資料卷 `yudao-boot_redis-data` |
| `yudao-server` | `yudao-server:${IMAGE_TAG}` | 由 `yudao-server/Dockerfile` 構建，埠 48080，只在 Compose 網路內訪問 |
| `web` | `nginx:1.28-alpine` | 對宿主機開放 `${WEB_PORT}`（預設 8080） |

容器之間透過服務名（`mysql`、`redis`、`yudao-server`）訪問。MySQL、Redis、後端預設不對映到宿主機，不會與本機已有的 3306、6379、48080 衝突；需要時取消 `docker-compose.yml` 中對應 `ports` 的註解。

## 前置條件

- Docker Engine + Docker Compose V2.20.2 及以上（`docker compose version` 可檢視）
- JDK 25、Maven（與原始碼根 `pom.xml` 的 `java.version` 一致）
- 已按前端專案的部署說明完成打包

## 1. 打包後端

在**原始碼根目錄**執行：

```shell
mvn clean package -pl yudao-server -am -Dmaven.test.skip=true
```

產物為 `yudao-server/target/yudao-server.jar`，`docker compose build` 時由 `yudao-server/Dockerfile` 複製進映象。

## 2. 準備前端產物

前端是獨立倉庫，這裡不構建前端原始碼。打包前確認前端生產環境配置：

- 瀏覽器存取地址使用 Nginx 的同源地址，例如 `http://localhost:8080`，不要寫 `yudao-server`、`127.0.0.1:48080` 等容器名或後端埠
- API 路徑為 `/admin-api`：`yudao-ui-admin-vue3` 為 `.env.prod` 的 `VITE_BASE_URL` + `VITE_API_URL`；`yudao-ui-admin-vben` 為 `apps/web-*/.env.production` 的 `VITE_BASE_URL`、`VITE_GLOB_API_URL`
- 前端 `VITE_APP_CAPTCHA_ENABLE` 與 `.env` 中的 `YUDAO_CAPTCHA_ENABLE` 一致

將打包產物目錄中的內容（包含 `index.html`）複製到 `script/docker-compose/web/dist/`，在**原始碼根目錄**執行：

```shell
mkdir -p script/docker-compose/web/dist
cp -R /path/to/前端打包產物目錄/. script/docker-compose/web/dist/
```

例如 `yudao-ui-admin-vue3` 執行 `pnpm build:prod` 後為 `dist-prod`；`yudao-ui-admin-vben` 執行 `pnpm build:antd` 後為 `apps/web-antd/dist`。

## 3. 配置環境變數

```shell
cd script/docker-compose
cp .env.example .env
```

按需修改 `.env`，至少替換 `MYSQL_ROOT_PASSWORD`、`MYSQL_PASSWORD`、`REDIS_PASSWORD` 三個示例密碼。

| 變數 | 預設值 | 說明 |
| --- | --- | --- |
| `WEB_PORT` | `8080` | 前端訪問埠 |
| `IMAGE_TAG` | `local` | 後端映象 tag |
| `MYSQL_DATABASE` | `ruoyi-vue-pro` | 資料庫名 |
| `MYSQL_ROOT_PASSWORD` | 示例值 | MySQL root 密碼，僅供初始化與運維使用 |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `yudao` / 示例值 | 應用使用的帳號，只擁有 `MYSQL_DATABASE` 庫許可權 |
| `REDIS_PASSWORD` | 示例值 | Redis 密碼 |
| `SPRING_PROFILES_ACTIVE` | `dev` | 後端 profile |
| `JAVA_OPTS` | `-Xms512m -Xmx512m ...` | JVM 引數 |
| `YUDAO_CAPTCHA_ENABLE` | `true` | 是否開啟登入驗證碼 |

後端的資料庫（主庫 `master`、從庫 `slave`）、Redis 連線，由 `docker-compose.yml` 透過環境變數覆蓋 `application-dev.yaml` 中的 `127.0.0.1` 等地址；其餘配置仍使用 `application.yaml`、`application-dev.yaml`。

## 4. 構建並啟動

以下命令均在 `script/docker-compose` 目錄執行：

```shell
# 檢查配置（變數缺失會直接報錯）
docker compose config

# 構建後端映象並啟動
docker compose up -d --build

# 檢視狀態與日誌
docker compose ps
docker compose logs -f yudao-server
```

首次啟動時 MySQL 需要匯入 SQL，`yudao-server` 會等到 MySQL、Redis 健康檢查透過後再啟動。日誌出現 `Started YudaoServerApplication` 後訪問：

- 管理後台：http://localhost:8080 （`WEB_PORT` 修改後對應調整）

## 5. 更新

```shell
# 後端：回到原始碼根目錄重新打包，再回到本目錄重建、重啟
cd ../..
mvn clean package -pl yudao-server -am -Dmaven.test.skip=true
cd script/docker-compose
docker compose up -d --build yudao-server

# 前端：清空 web/dist/ 內的檔案（保留 dist 目錄本身）後複製新產物，再重啟 web；修改 nginx/default.conf 後同樣執行
rm -rf web/dist/*
cp -R /path/to/前端打包產物目錄/. web/dist/
docker compose restart web
```

如需回滾，可在打包前修改 `.env` 的 `IMAGE_TAG`，保留舊 tag 的映象。

## 6. 停止與資料

```shell
# 停止並刪除容器，保留資料卷
docker compose down
```

**不要執行 `docker compose down -v`**，它會刪除 `yudao-boot_mysql-data`、`yudao-boot_redis-data` 資料卷，資料庫內容將全部丟失。

## 資料庫初始化說明

- SQL 只在 `mysql-data` 資料卷為空（首次啟動）時執行一次；之後修改 SQL 檔案、`.env` 中的 `MYSQL_*` 帳號密碼，都不會作用於已有資料庫。
- 首次匯入中途失敗（例如容器被強制停止），資料卷會處於半初始化狀態，需要確認資料可丟棄後執行 `docker compose down`、`docker volume rm yudao-boot_mysql-data` 再重新啟動。
- 已有資料卷升級到新版本時，SQL 不會自動執行。請先備份，再手動執行對應的升級 SQL，例如：

```shell
docker compose exec -T mysql sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' < /path/to/upgrade.sql
```

- 使用外部 MySQL 時：自行匯入 `sql/mysql/ruoyi-vue-pro.sql`、`quartz.sql`、`member.sql`、`report.sql`、`orderfood.sql`、`jimureport.sql`（開發體驗可另匯入 `orderfood-demo.sql`），刪除 `docker-compose.yml` 中的 `mysql` 服務及 `yudao-server` 對它的 `depends_on`，並把 `SPRING_DATASOURCE_DYNAMIC_DATASOURCE_MASTER_*`、`SLAVE_*` 改為外部地址；容器內的 `127.0.0.1` 指向容器自身，不是宿主機。

## 其他分支同步替換點

本目錄按 JDK 25 + Spring Boot 4.x 分支編寫（`yudao-server/Dockerfile` 基礎映象 `eclipse-temurin:25-jre`，Redis 使用 `SPRING_DATA_REDIS_*`）。與其他分支同步時，只需替換：

| 分支 | 後端 Dockerfile 基礎映象 | Redis 環境變數字首 |
| --- | --- | --- |
| JDK 8 + Spring Boot 2.x | `eclipse-temurin:8-jre` | `SPRING_REDIS_*`（`spring.redis.*`） |
| JDK 17 + Spring Boot 3.x | `eclipse-temurin:17-jre` | `SPRING_DATA_REDIS_*`（`spring.data.redis.*`） |
| JDK 25 + Spring Boot 4.x | `eclipse-temurin:25-jre` | `SPRING_DATA_REDIS_*`（`spring.data.redis.*`） |

並核對該分支 `yudao-server/src/main/resources/application-*.yaml` 的資料來源、Redis 設定項與 `sql/mysql` 下的 SQL 檔名。
