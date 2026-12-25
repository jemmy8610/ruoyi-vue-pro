## AdoptOpenJDK 停止釋出 OpenJDK 二進位制，而 Eclipse Temurin 是它的延伸，提供更好的穩定性
## 感謝復旦核博士的建議！灰子哥，牛皮！
FROM eclipse-temurin:25-jre

## 建立目錄，並使用它作為工作目錄
RUN mkdir -p /yudao-server
WORKDIR /yudao-server
## 將後端專案的 Jar 檔案，複製到映象中
COPY ./target/yudao-server.jar app.jar

## 設定 TZ 時區
ENV TZ=Asia/Shanghai
## 設定 JAVA_OPTS 環境變數，可透過 docker run -e "JAVA_OPTS=" 進行覆蓋
ENV JAVA_OPTS="-Xms512m -Xmx512m -Djava.security.egd=file:/dev/./urandom"

## 應用引數
ENV ARGS=""

## 暴露後端專案的 48080 埠
EXPOSE 48080

## 啟動後端專案
CMD java ${JAVA_OPTS} -jar app.jar $ARGS
