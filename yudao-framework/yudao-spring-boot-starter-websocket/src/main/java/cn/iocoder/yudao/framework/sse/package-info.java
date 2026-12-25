/**
 * SSE（Server-Sent Events）框架，支援多節點的廣播
 *
 * 與 WebSocket 框架相互獨立：訊息、傳送器、Consumer、配置與連線管理各自一套，只複用 MQ 的連線範本。分包與 WebSocket 對齊：
 * 1. config：設定項與自動配置
 * 2. core.controller：connect、close 介面
 * 3. core.message：SSE 訊息
 * 4. core.sender：傳送器，local、redis、rocketmq、rabbitmq、kafka 子包為各自的傳送器與 Consumer
 * 5. core.session：連線、連線管理、關閉原因
 * 6. core.codec：事件幀編碼、響應頭
 * 7. core.scheduler：心跳、權杖過期與殭屍連線清理、優雅停機
 */
package cn.iocoder.yudao.framework.sse;
