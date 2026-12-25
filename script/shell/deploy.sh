#!/bin/bash
set -e

DATE=$(date +%Y%m%d%H%M)
# 基礎路徑
BASE_PATH=/work/projects/yudao-server
# 編譯後 jar 的地址。部署時，Jenkins 會上傳 jar 包到該目錄下
SOURCE_PATH=$BASE_PATH/build
# 服務名稱。同時約定部署服務的 jar 包名字也為它。
SERVER_NAME=yudao-server
# 環境
PROFILES_ACTIVE=development
# 健康檢查 URL
HEALTH_CHECK_URL=http://127.0.0.1:48080/actuator/health/

# heapError 存放路徑
HEAP_ERROR_PATH=$BASE_PATH/heapError
# JVM 引數
JAVA_OPS="-Xms512m -Xmx512m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$HEAP_ERROR_PATH"

# SkyWalking Agent 配置
#export SW_AGENT_NAME=$SERVER_NAME
#export SW_AGENT_COLLECTOR_BACKEND_SERVICES=192.168.0.84:11800
#export SW_GRPC_LOG_SERVER_HOST=192.168.0.84
#export SW_AGENT_TRACE_IGNORE_PATH="Redisson/PING,/actuator/**,/admin/**"
#export JAVA_AGENT=-javaagent:/work/skywalking/apache-skywalking-apm-bin/agent/skywalking-agent.jar

# 備份
function backup() {
    # 如果不存在，則無需備份
    if [ ! -f "$BASE_PATH/$SERVER_NAME.jar" ]; then
        echo "[backup] $BASE_PATH/$SERVER_NAME.jar 不存在，跳過備份"
    # 如果存在，則備份到 backup 目錄下，使用時間作為字尾
    else
        echo "[backup] 開始備份 $SERVER_NAME ..."
        cp $BASE_PATH/$SERVER_NAME.jar $BASE_PATH/backup/$SERVER_NAME-$DATE.jar
        echo "[backup] 備份 $SERVER_NAME 完成"
    fi
}

# 最新構建程式碼 移動到專案環境
function transfer() {
    echo "[transfer] 開始轉移 $SERVER_NAME.jar"

    # 刪除原 jar 包
    if [ ! -f "$BASE_PATH/$SERVER_NAME.jar" ]; then
        echo "[transfer] $BASE_PATH/$SERVER_NAME.jar 不存在，跳過刪除"
    else
        echo "[transfer] 移除 $BASE_PATH/$SERVER_NAME.jar 完成"
        rm $BASE_PATH/$SERVER_NAME.jar
    fi

    # 複製新 jar 包
    echo "[transfer] 從 $SOURCE_PATH 中取得 $SERVER_NAME.jar 並遷移至 $BASE_PATH ...."
    cp $SOURCE_PATH/$SERVER_NAME.jar $BASE_PATH

    echo "[transfer] 轉移 $SERVER_NAME.jar 完成"
}

# 停止：優雅關閉之前已經啟動的服務
function stop() {
    echo "[stop] 開始停止 $BASE_PATH/$SERVER_NAME"
    PID=$(ps -ef | grep $BASE_PATH/$SERVER_NAME | grep -v "grep" | awk '{print $2}')
    # 如果 Java 服務啟動中，則進行關閉
    if [ -n "$PID" ]; then
        # 正常關閉
        echo "[stop] $BASE_PATH/$SERVER_NAME 執行中，開始 kill [$PID]"
        kill -15 $PID
        # 等待最大 120 秒，直到關閉完成。
        for ((i = 0; i < 120; i++))
            do
                sleep 1
                PID=$(ps -ef | grep $BASE_PATH/$SERVER_NAME | grep -v "grep" | awk '{print $2}')
                if [ -n "$PID" ]; then
                    echo -e ".\c"
                else
                    echo "[stop] 停止 $BASE_PATH/$SERVER_NAME 成功"
                    break
                fi
		    done

        # 如果正常關閉失敗，那麼進行強制 kill -9 進行關閉
        if [ -n "$PID" ]; then
            echo "[stop] $BASE_PATH/$SERVER_NAME 失敗，強制 kill -9 $PID"
            kill -9 $PID
        fi
    # 如果 Java 服務未啟動，則無需關閉
    else
        echo "[stop] $BASE_PATH/$SERVER_NAME 未啟動，無需停止"
    fi
}

# 啟動：啟動後端專案
function start() {
    # 開啟啟動前，列印啟動引數
    echo "[start] 開始啟動 $BASE_PATH/$SERVER_NAME"
    echo "[start] JAVA_OPS: $JAVA_OPS"
    echo "[start] JAVA_AGENT: $JAVA_AGENT"
    echo "[start] PROFILES: $PROFILES_ACTIVE"

    # 開始啟動
    BUILD_ID=dontKillMe nohup java -server $JAVA_OPS $JAVA_AGENT -jar $BASE_PATH/$SERVER_NAME.jar --spring.profiles.active=$PROFILES_ACTIVE &
    echo "[start] 啟動 $BASE_PATH/$SERVER_NAME 完成"
}

# 健康檢查：自動判斷後端專案是否正常啟動
function healthCheck() {
    # 如果配置健康檢查，則進行健康檢查
    if [ -n "$HEALTH_CHECK_URL" ]; then
        # 健康檢查最大 120 秒，直到健康檢查透過
        echo "[healthCheck] 開始透過 $HEALTH_CHECK_URL 地址，進行健康檢查";
        for ((i = 0; i < 120; i++))
            do
                # 請求健康檢查地址，只取得狀態碼。
                result=`curl -I -m 10 -o /dev/null -s -w %{http_code} $HEALTH_CHECK_URL || echo "000"`
                # 如果狀態碼為 200，則說明健康檢查透過
                if [ "$result" == "200" ]; then
                    echo "[healthCheck] 健康檢查透過";
                    break
                # 如果狀態碼非 200，則說明未透過。sleep 1 秒後，繼續重試
                else
                    echo -e ".\c"
                    sleep 1
                fi
            done

        # 健康檢查未透過，則異常退出 shell 指令碼，不繼續部署。
        if [ ! "$result" == "200" ]; then
            echo "[healthCheck] 健康檢查不透過，可能部署失敗。檢視日誌，自行判斷是否啟動成功";
            tail -n 10 nohup.out
            exit 1;
        # 健康檢查透過，列印最後 10 行日誌，可能部署的人想看下日誌。
        else
            tail -n 10 nohup.out
        fi
    # 如果未配置健康檢查，則 sleep 120 秒，人工看日誌是否部署成功。
    else
        echo "[healthCheck] HEALTH_CHECK_URL 未配置，開始 sleep 120 秒";
        sleep 120
        echo "[healthCheck] sleep 120 秒完成，檢視日誌，自行判斷是否啟動成功";
        tail -n 50 nohup.out
    fi
}

# 部署
function deploy() {
    cd $BASE_PATH
    # 備份原 jar
    backup
    # 停止 Java 服務
    stop
    # 部署新 jar
    transfer
    # 啟動 Java 服務
    start
    # 健康檢查
    healthCheck
}

deploy
