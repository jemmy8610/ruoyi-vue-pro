## 0. 友情提示

在 `sql/tools` 目錄下，我們提供一些資料庫相關的工具，包括測試資料庫的快速啟動、MySQL 轉換其它資料庫等等。

注意！所有的操作，必須在 `sql/tools` 目錄下執行。

## 1. 測試資料庫的快速啟動

基於 Docker Compose，快速啟動 MySQL、Oracle、PostgreSQL、SQL Server、OceanBase、TiDB、MogDB 等資料庫。

注意！使用 Docker Compose 啟動完測試資料後，因為會自動匯入專案的 SQL 指令碼，所以可能需要等待 1-2 分鐘。

### 1.1 MySQL

```Bash
docker compose up -d mysql
```

#### 1.2 Oracle

```Bash
## x86 版本
docker compose up -d oracle

## MacBook Apple Silicon
docker compose up -d oracle_m1
```

> 注意：如果使用 MacBook Apple Silicon 版本，它的 ORACLE_SID 不是 XE，而是 FREE！！！

> 注意：專案 Oracle 指令碼使用 `varchar2(n char)` 保持和 MySQL `varchar(n)` 一致的字元長度語義，索引、約束、序列名不超過 30 位元組（Oracle 12.2 以下或 `COMPATIBLE` < 12.2 時的識別符號長度上限）。使用 `sqlplus` 手動匯入時，需要先執行 `SET DEFINE OFF`，避免資料裡的 `&` 被當作變數替換；建議同時執行 `WHENEVER SQLERROR EXIT SQL.SQLCODE`，遇到錯誤立即停止。

### 1.3 PostgreSQL

```Bash
docker compose up -d postgres
```

### 1.4 SQL Server

```Bash
docker compose up -d sqlserver
# 注意：啟動完 sqlserver 後，需要手動再執行如下命令，因為 SQL Server 不支援初始化指令碼
docker compose exec sqlserver bash /tmp/create_schema.sh
```

### 1.5 DM 達夢

① 下載達夢 Docker 映象：<https://eco.dameng.com/download/> 地址，點選“Docker 映象”選項，進行下載。

② 載入映象檔案，在映象 tar 檔案所在目錄執行：

```Bash
docker load -i dm8_20240715_x86_rh6_rq_single.tar
```

③ 在專案 `sql/tools` 目錄下執行：

```Bash
docker compose up -d dm8
# 注意：啟動完 dm 後，需要手動再執行如下命令，因為 dm 不支援初始化指令碼
docker compose exec dm8 bash -c 'printf "SET DEFINE OFF;\n" > /tmp/schema-with-define-off.sql && cat /tmp/schema.sql >> /tmp/schema-with-define-off.sql && /opt/dmdbms/bin/disql SYSDBA/SYSDBA001 \`/tmp/schema-with-define-off.sql'
exit
```

> 注意：專案 DM8 指令碼使用 `varchar(n char)` 保持和 MySQL `varchar(n)` 一致的字元長度語義，建議初始化 DM8 時使用 `PAGE_SIZE=16`、`UNICODE_FLAG=1`。`sql/tools/docker-compose.yaml` 已按該配置提供示例。使用 `disql` 匯入時需要先執行 `SET DEFINE OFF;`，避免資料裡的 `&` 被當作變數替換。

### 1.6 KingbaseES 人大金倉

① 下載人大金倉 Docker 映象：

* [x86_64 版本](https://kingbase.oss-cn-beijing.aliyuncs.com/KESV8R3/V009R001C001B0025-安裝包-docker/x86_64/kdb_x86_64_V009R001C001B0025.tar) 【Windows 選擇這個】
* [aarch64 版本](https://kingbase.oss-cn-beijing.aliyuncs.com/KESV8R3/V009R001C001B0025-安裝包-docker/aarch64/kdb_aarch64_V009R001C001B0025.tar) 【MacBook Apple Silicon 選擇這個】

② 載入映象檔案，在映象 tar 檔案所在目錄執行：

```Bash
docker load -i kdb_x86_64_V009R001C001B0025.tar
```

③ 在專案 `sql/tools` 目錄下執行：

```Bash
docker compose up -d kingbase
# 注意：啟動完 kingbase 後，需要手動再執行如下命令
docker compose exec kingbase bash -c 'ksql -U $DB_USER -d test -f /tmp/schema.sql'
```

### 1.7 華為 OpenGauss

```Bash
docker compose up -d opengauss
# 注意：啟動完 opengauss 後，需要手動再執行如下命令
docker compose exec opengauss bash -c '/usr/local/opengauss/bin/gsql -U $GS_USERNAME -W $GS_PASSWORD -d postgres -f /tmp/schema.sql'
```

### 1.8 HighGo 瀚高資料庫

① 下載瀚高官方 Docker 映象，並載入映象檔案。載入後，將映象打成本地標籤：

```Bash
docker load -i <highgo-image>.tar
docker tag <image>:<tag> highgo:local
```

② 在專案 `sql/tools` 目錄下執行：

```Bash
docker compose up -d highgo
```

> 注意：`highgo` 服務屬於 `highgo` profile，執行 `docker compose up -d` 時不會啟動，需要像上面一樣指定服務名。不同瀚高映象的資料目錄可能不同，如果容器無法啟動，請按映象實際 `PGDATA` 修改 `docker-compose.yaml` 中的 `highgo` 資料卷掛載目錄。

③ 初始化資料庫：使用 `postgres:14.2` 映象中的 `psql` 客戶端，建立 `ruoyi-vue-pro` 資料庫，並依次匯入 `sql/highgo/quartz.sql`、`sql/highgo/ruoyi-vue-pro.sql`：

```Bash
HIGHGO_PASSWORD='資料庫密碼' docker compose run --rm highgo-init
```

> 注意：預設使用瀚高的 `highgo` 帳號連線 `highgo` 資料庫執行建庫，可以透過 `HIGHGO_USER`、`HIGHGO_MAINTENANCE_DB` 環境變數修改；密碼以映象或安裝時的實際設定為準，指令碼不會修改資料庫的認證配置。初始化只允許建立全新的資料庫：資料庫已存在（包括空庫）或重複執行時，指令碼拒絕匯入並返回非零狀態；匯入失敗時保留資料庫便於排查。該入口只適用於 PostgreSQL 客戶端支援的認證方式（例如 md5、scram-sha-256），資料庫開啟 SM3 等專有認證時，請使用瀚高客戶端手動執行上述兩個 SQL 檔案。

④ 專案可以使用 PostgreSQL JDBC 驅動（`jdbc:postgresql://127.0.0.1:5866/ruoyi-vue-pro`），也可以使用瀚高 JDBC 驅動（`jdbc:highgo://127.0.0.1:5866/ruoyi-vue-pro`），兩者都按 PostgreSQL 處理序列主鍵、Quartz 等差異，`url` 需要與 `driver-class-name` 配對。驅動需要引入到 `yudao-server/pom.xml` 的 `<dependencies>` 中：`yudao-spring-boot-starter-mybatis` 中的 `org.postgresql:postgresql` 是 `optional` 依賴，只在 `yudao-dependencies` 中宣告版本也不會引入 jar 包。詳見 [《國產信創資料庫》](https://doc.iocoder.cn/xinchuang-db/#_4-highgo-瀚高資料庫) 文件。

### 1.9 OceanBase

使用 OceanBase 社群版的 MySQL 模式，支援 x86_64 和 MacBook Apple Silicon。Docker 建議至少分配 8 GB 記憶體；同時執行 MySQL、Elasticsearch 等服務時，建議分配 12 GB 或更多，確保 OceanBase 啟動檢查所需的 6 GB 可用記憶體。首次啟動需要等待幾分鐘。

① 啟動資料庫，等待租戶連線健康檢查透過：

```Bash
docker compose up -d --wait --wait-timeout 300 oceanbase
```

② 手動匯入專案和 Quartz SQL（指令碼會重建同名表，僅用於初始化測試資料庫）：

```Bash
docker compose exec oceanbase bash /tmp/create_schema.sh
```

③ 專案繼續使用 MySQL JDBC 驅動，將資料來源設定中的地址、帳號和密碼修改為：

```yaml
url: jdbc:mysql://127.0.0.1:2881/ruoyi-vue-pro?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&nullCatalogMeansCurrent=true&rewriteBatchedStatements=true
username: root@test
password: 123456
```

> 注意：`root@test` 連線的是 MySQL 模式的 `test` 租戶。配置了多個資料來源時，需要同步修改對應配置。資料和部署配置分別儲存在 `oceanbase`、`oceanbase_config` 資料卷中，重啟不需要重新匯入 SQL。映象說明見 [OceanBase 官方文件](https://github.com/oceanbase/docker-images/blob/main/oceanbase-ce/README_CN.md)。

### 1.10 TiDB

使用 TiDB v8.5.8 官方映象，啟動 PD、TiKV、TiDB 各 1 個節點的測試叢集，支援 x86_64 和 MacBook Apple Silicon。相關服務屬於 `tidb` profile，執行 `docker compose up -d` 時不會啟動。

① 啟動資料庫，等待 TiDB 健康檢查透過：

```Bash
docker compose up -d --wait --wait-timeout 300 tidb
```

② 初始化資料庫：設定 `root` 密碼為 `123456`，建立 `ruoyi-vue-pro` 資料庫，並依次匯入 `sql/mysql/ruoyi-vue-pro.sql`、`sql/mysql/quartz.sql`：

```Bash
docker compose run --rm tidb-init
```

> 注意：TiDB 直接複用 MySQL 指令碼，不需要單獨的 TiDB 指令碼。初始化只允許建立全新的資料庫：資料庫已存在（包括空庫）或重複執行時，指令碼拒絕匯入並返回非零狀態，避免重建已有的同名表；匯入失敗時保留資料庫便於排查，重新初始化需要刪除資料卷。`TIDB_PASSWORD` 只允許字母、數字和 `_ . @ # % + = -` 字元。

③ 專案繼續使用 MySQL JDBC 驅動，將資料來源設定中的地址、帳號和密碼修改為：

```yaml
url: jdbc:mysql://127.0.0.1:4000/ruoyi-vue-pro?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&nullCatalogMeansCurrent=true&rewriteBatchedStatements=true
username: root
password: 123456
```

> 注意：埠只繫結本機 `127.0.0.1:4000`。資料儲存在 `tidb_pd`、`tidb_tikv` 資料卷中，重啟不需要重新匯入 SQL。如需重建，執行 `docker compose down tidb tidb-tikv tidb-pd` 後，刪除 `ruoyi-vue-pro_tidb_pd`、`ruoyi-vue-pro_tidb_tikv` 資料卷。該環境僅用於開發測試，生產部署見 [TiDB 官方文件](https://docs.pingcap.com/zh/tidb/v8.5/production-deployment-using-tiup/)。

### 1.11 華為 GaussDB

GaussDB 沒有官方 Docker 映象，需要自行安裝，例如華為雲官網的 [GaussDB 混合雲開發者版](https://www.huaweicloud.com/intl/zh-cn/product/gaussdb/download.html)（官方宣告僅供個人學習、適配驗證或測試，不得用於商業用途）。專案複用 `sql/opengauss` 指令碼，匯入到 PG 相容模式的資料庫中。

① 初始化資料庫：在安裝了 GaussDB `gsql` 客戶端的機器上（例如以資料庫安裝使用者登入 GaussDB 伺服器，並複製專案的 `sql` 目錄），使用具有 CREATEDB 許可權的帳號執行：

```Bash
GAUSSDB_PORT='資料庫埠' GAUSSDB_USER='資料庫帳號' GAUSSDB_PASSWORD='資料庫密碼' bash gaussdb/create_schema.sh
```

> 注意：指令碼建立 PG 相容模式（`DBCOMPATIBILITY = 'PG'`）、UTF8 編碼的 `ruoyi-vue-pro` 資料庫，依次匯入 `sql/opengauss/quartz.sql`、`sql/opengauss/ruoyi-vue-pro.sql`。GaussDB 預設建立的是 A（Oracle）相容模式的資料庫，專案指令碼需要使用 PG 相容模式。GaussDB 已內建 `dual` 檢視，原指令碼開頭的 `DROP TABLE IF EXISTS dual` 會報 `"dual" is not a table` 錯誤，所以指令碼只跳過建立 `dual` 表的一段，不修改內建檢視，其餘 SQL 保持不變；該段格式與預期不一致，或者未檢測到內建 `dual` 檢視時，拒絕匯入。初始化只允許建立全新的資料庫：資料庫已存在（包括空庫）或重複執行時，指令碼拒絕匯入並返回非零狀態；匯入失敗時保留資料庫便於排查。

> 注意：`GAUSSDB_HOST` 為空時，使用本機 Unix Socket 連線；遠端連線時，需要在 `gs_hba.conf`（不是 `pg_hba.conf`）中為該帳號、客戶端地址配置密碼認證（例如 sha256），不要使用 trust。GaussDB 的初始使用者不允許遠端連線，專案請使用單獨建立的帳號。

② 專案使用 GaussDB 原生 JDBC 驅動（`com.huawei.gaussdb.jdbc.Driver`，`jdbc:gaussdb://127.0.0.1:埠/ruoyi-vue-pro`），按 PostgreSQL 處理序列主鍵、Quartz、工作流等差異，驅動需要引入到 `yudao-server/pom.xml` 的 `<dependencies>` 中。詳見 [《國產信創資料庫》](https://doc.iocoder.cn/xinchuang-db/#_7-華為-gaussdb-資料庫) 文件。

### 1.12 MogDB

使用雲和恩墨官方 MogDB 5.0.0 容器映象（官方說明僅用於測試），支援 x86_64 和 MacBook Apple Silicon。`mogdb` 服務屬於 `mogdb` profile，執行 `docker compose up -d` 時不會啟動。

① 啟動資料庫：

```Bash
docker compose up -d mogdb
```

② 初始化資料庫：建立 PG 相容模式（`DBCOMPATIBILITY = 'PG'`）、UTF8 編碼的 `ruoyi-vue-pro` 資料庫，所有者為 `mogdb` 使用者，並依次匯入 `sql/opengauss/quartz.sql`、`sql/opengauss/ruoyi-vue-pro.sql`：

```Bash
docker compose exec -u omm mogdb bash /tmp/create_schema.sh
```

> 注意：MogDB 預設建立的是 A（Oracle）相容模式的資料庫，`varchar(n)` 按位元組計算長度，匯入專案指令碼時會在中文資料處報 `value too long for type character varying(32)` 錯誤，所以需要使用 PG 相容模式。初始化只允許建立全新的資料庫：資料庫已存在（包括空庫）或重複執行時，指令碼拒絕匯入並返回非零狀態；匯入失敗時保留資料庫便於排查，重新初始化需要執行 `docker compose down mogdb` 後，刪除 `ruoyi-vue-pro_mogdb` 資料卷。

③ 專案使用 openGauss JDBC 驅動（`org.opengauss.Driver`），將資料來源設定中的地址、帳號和密碼修改為：

```yaml
url: jdbc:opengauss://127.0.0.1:15432/ruoyi-vue-pro
username: mogdb
password: Yudao@2024
```

> 注意：埠只繫結本機 `127.0.0.1:15432`；`omm` 初始使用者不允許遠端連線，專案使用 `mogdb` 使用者。`jdbc:opengauss:` 按 PostgreSQL 處理序列主鍵、Quartz 等差異，驅動需要引入到 `yudao-server/pom.xml` 的 `<dependencies>` 中。詳見 [《國產信創資料庫》](https://doc.iocoder.cn/xinchuang-db/#_11-雲和恩墨-mogdb-資料庫) 文件。

### 1.13 神通資料庫

神通資料庫需要自行安裝，安裝介質和授權請透過 [神通官方下載中心](http://shentongdata.com/index.php/download/list-27) 取得。專案複用 `sql/opengauss` 指令碼，預設仍然使用 MySQL。

① 初始化資料庫：建立神通帳號時，會自動建立同名的模式，專案的表建立在該模式中（`url` 中的 `currentSchema` 引數不生效）。神通已內建 `dual`，且 `varchar` 最大長度為 8000，所以先在 `sql/tools` 目錄下生成臨時指令碼：只跳過建立 `dual` 表的一段，並將 `varchar(10240)` 改為 `text`，其餘 SQL 保持不變：

```Bash
sed -e '/^-- Table structure for dual$/,/^-- @formatter:on$/d' -e 's/varchar(10240)/text/' ../opengauss/ruoyi-vue-pro.sql > /tmp/ruoyi-vue-pro-shentong.sql
```

使用神通的客戶端或其它 JDBC 工具，以該帳號執行 `/tmp/ruoyi-vue-pro-shentong.sql`。匯入完成後，再執行如下 SQL，讓 `system_menu` 的主鍵預設使用 `system_menu_seq` 序列（程式碼產生的選單 SQL 與 Oracle、達夢相同，插入選單時不指定主鍵）：

```sql
ALTER TABLE system_menu ALTER COLUMN id SET DEFAULT nextval('system_menu_seq');
```

如需使用 Quartz 排程任務，再以該帳號執行 Quartz 的臨時指令碼：只將 `bytea` 欄位改為神通的 `BLOB`（`bytea` 欄位在神通上無法讀取任務資料），其餘 SQL 保持不變：

```Bash
sed 's/ bytea / BLOB /' ../opengauss/quartz.sql > /tmp/quartz-shentong.sql
```

> 注意：該 Quartz 指令碼用於全新初始化，不支援把已有資料的 `bytea` 欄位轉換為 `BLOB`。Quartz 使用預設的 `StdJDBCDelegate`，不需要設定 `driverDelegateClass`，也不要開啟 `useProperties`（任務引數包含 `Long` 等非字串型別）。`application-local.yaml` 預設排除了 Quartz 的自動配置，需要使用時，從 `spring.autoconfigure.exclude` 列表中刪除 `QuartzAutoConfiguration` 這一行即可；不要透過啟動引數單獨設定 `spring.autoconfigure.exclude`，否則會覆蓋整個排除列表。

② 專案使用神通 JDBC 驅動（`com.oscar.Driver`），使用序列主鍵（複用 MyBatis Plus 的 `PostgreKeyGenerator`），分頁使用 MyBatis Plus 內建的神通方言。將資料來源設定中的地址、帳號和密碼修改為：

```yaml
url: jdbc:oscar://127.0.0.1:2003/OSRDB
username: 神通帳號
password: 神通密碼
```

驅動需要引入到 `yudao-server/pom.xml` 的 `<dependencies>` 中（`yudao-dependencies`、`yudao-spring-boot-starter-mybatis` 不包含該驅動）：

```xml
<dependency>
    <groupId>com.shentongdata</groupId>
    <artifactId>oscarJDBC8</artifactId>
    <version>4.1.152</version>
</dependency>
```

> 注意：該驅動是 Maven 中央倉庫上 `com.shentongdata` 釋出的版本，不是神通官方下載中心的配套認證版本。專案適配時使用的是神通 7.0.14，其它版本請自行驗證。

③ 工作流：神通驅動返回的資料庫產品名為 `OSCAR`，Flowable 無法自動識別，專案會在未設定 `flowable.database-type` 時，將其按 `oracle` 處理（使用 Flowable 內建的 Oracle 建表指令碼，`BLOB`、`CLOB` 欄位及大寫的表名）。啟用 BPM 模組後，Flowable 按預設的 `flowable.database-schema-update: true` 自動建立 Flowable 引擎的 `ACT_`、`FLW_` 表；BPM 模組的 `bpm_` 業務表不會自動建立，需要先按 [《工作流 · 功能開啟》](https://doc.iocoder.cn/bpm/) 取得 BPM 的 SQL，轉換為神通可以執行的 SQL（包括 `bpm_` 表對應的序列）後匯入。如果顯式設定了 `flowable.database-type`，以顯式設定為準，神通需要設定為 `oracle`，不要設定為 `postgres`。

## 1.X 容器的銷燬重建

開發測試過程中，有時候需要建立全新幹淨的資料庫。由於測試資料 Docker 容器採用資料卷 Volume 掛載資料庫例項的資料目錄，因此銷燬資料需要停止容器後，刪除資料卷，然後再重新建立容器。

以 postgres 為例，操作如下：

```Bash
docker compose down postgres
docker volume rm ruoyi-vue-pro_postgres
```

## 2. MySQL 轉換其它資料庫

專案提供了 `sql/tools/convertor.py` 指令碼，支援將 MySQL 轉換為 Oracle、PostgreSQL、SQL Server、達夢、人大金倉、OpenGauss、瀚高、OceanBase 等資料庫的指令碼。

### 2.1 實現原理

透過讀取 MySQL 的 `sql/mysql/ruoyi-vue-pro.sql` 資料庫檔案，轉換成對應的資料庫指令碼。

### 2.2 使用方法

① 安裝依賴庫 `simple-ddl-parser`

```bash
pip install simple-ddl-parser
# pip3 install simple-ddl-parser
```

② 在 `sql/tools/` 目錄下，執行如下命令列印生成 postgres 的指令碼內容，其他可選引數有：`oracle`、`sqlserver`、`dm8`、`kingbase`、`opengauss`、`highgo`、`oceanbase`：

```Bash
python3 convertor.py postgres
# python3 convertor.py postgres > tmp.sql
# python3 convertor.py highgo ../mysql/ruoyi-vue-pro.sql > ../highgo/ruoyi-vue-pro.sql
```

程式將 SQL 指令碼列印到終端，可以重定向到臨時檔案 `tmp.sql`。

確認無誤後，可以利用 IDEA 進行格式化。當然，也可以直接匯入到資料庫中。

PostgreSQL、人大金倉、OpenGauss 和瀚高的轉換指令碼將 MySQL 的 `JSON` 列對映為 `text`，以相容 MyBatis 用字串讀寫 JSON。如果舊指令碼已經生成了 `jsonb` 列，請備份後按實際表結構遷移。以 FMS 會計科目為例：

```sql
ALTER TABLE fms_subject
    ALTER COLUMN auxiliary_type_ids TYPE text USING auxiliary_type_ids::text,
    ALTER COLUMN currency_ids TYPE text USING currency_ids::text;
```

自定義的 JSONB 索引、約束和預設值應在遷移前單獨核對。

### 2.3 OceanBase MySQL 模式

OceanBase MySQL 模式保留原始 MySQL SQL，不經過其它資料庫的欄位型別和索引轉換。更新 MySQL 指令碼後，可透過以下命令同步生成：

```Bash
python3 convertor.py oceanbase ../mysql/ruoyi-vue-pro.sql > ../oceanbase/ruoyi-vue-pro.sql
python3 convertor.py oceanbase ../mysql/quartz.sql > ../oceanbase/quartz.sql
```
