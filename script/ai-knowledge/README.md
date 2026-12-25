# AI 知識庫增強元件

知識庫的兩個可選元件，預設不啟動，也不隨 `script/docker-compose/docker-compose.yml` 啟動：

- **docling-serve**：獨立的文件解析服務，知識庫“解析引擎”選 Docling 時使用（版式、表格、掃描頁 OCR、圖片）；
- **Elasticsearch**：知識庫的全文檢索、混合檢索。

兩者互不依賴，可以只啟動其中一個。

## 啟動

```bash
cd ruoyi-vue-pro/script/ai-knowledge
# 全部啟動
docker compose up -d
# 只啟動 Docling
docker compose up -d docling-serve
# 檢視健康狀態：STATUS 為 healthy 後再使用；Docling 首次啟動需要下載模型，約 1-3 分鐘
docker compose ps
```

停止：`docker compose down`；同時刪除 Elasticsearch 資料：`docker compose down -v`。

## 埠

| 服務 | 本機地址 | 說明 |
| --- | --- | --- |
| docling-serve | `http://127.0.0.1:5001` | 只繫結迴環地址，`DOCLING_PORT` 可改 |
| Elasticsearch | `http://127.0.0.1:9200` | 只繫結迴環地址，`ELASTICSEARCH_PORT` 可改 |

## 環境變數

在本目錄新建 `.env` 或執行前 `export`：

| 變數 | 預設值 | 說明 |
| --- | --- | --- |
| `DOCLING_SERVE_VERSION` | `latest` | docling-serve 映象版本；生產請固定版本 |
| `DOCLING_API_KEY` | 空 | docling-serve 的 API Key；為空不權限驗證。芋道讀取同名環境變數，兩邊取同一個值 |
| `DOCLING_MAX_DOCUMENT_TIMEOUT` | `600` | 單文件最長處理秒數，應不小於芋道的 `docling.timeout`（預設 5 分鐘） |
| `DOCLING_WORKERS` | `3` | 處理執行緒數；芋道的 `docling.concurrency` 不宜超過它 |
| `ELASTICSEARCH_VERSION` | `8.5.3` | Elasticsearch 映象版本 |

## 芋道配置

在 `yudao-server` 的 `application-local.yaml`（或環境變數）中開啟，其它項見 `application.yaml` 的 `yudao.ai1.knowledge` 段：

```yaml
yudao:
  ai:
    knowledge:
      docling:
        enabled: true
        url: http://127.0.0.1:5001
      elasticsearch:
        enabled: true
        uris: http://127.0.0.1:9200
```

Docling、Elasticsearch 地址屬於部署配置，可以是內網地址，芋道直接訪問，不需要額外配置白名單。

yudao-server 也執行在 Docker 中時，把地址改為宿主機地址（例如 macOS / Windows 的 `http://host.docker.internal:5001`），或讓兩邊加入同一個 Docker 網路後使用服務名（`http://docling-serve:5001`、`http://elasticsearch:9200`）。

## 驗證

```bash
# Docling：健康檢查返回 HTTP 200
curl -fsS -o /dev/null -w "%{http_code}\n" http://127.0.0.1:5001/health
# Docling：轉換一個檔案（開啟 API Key 時加 -H "X-Api-Key: $DOCLING_API_KEY"）
curl -fsS -X POST http://127.0.0.1:5001/v1/convert/file -F "files=@/path/to/sample.pdf" | head -c 500
# Elasticsearch：status 為 green 或 yellow
curl -fsS http://127.0.0.1:9200/_cluster/health
```

芋道側：在「知識庫配置」新建知識庫，“解析引擎”選擇 Docling 並上傳 PDF，文件處理完成後在文件預覽中檢視 Markdown、解析摘要；檢索模式選擇全文或混合時，召回測試能返回結果。

## 中文分詞

示例映象不包含 analysis-ik 外掛，芋道在 `analyzer: AUTO` 時自動退回 standard 分詞（中文按字切分）。需要中文分詞時，用自帶 analysis-ik 的 Elasticsearch 映象替換 `docker-compose.yml` 中的 image，並保持 `analyzer: AUTO`。
