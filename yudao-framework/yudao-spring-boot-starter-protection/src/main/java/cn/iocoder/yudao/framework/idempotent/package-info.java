/**
 * 冪等元件，參考 https://github.com/it4alla/idempotent 專案實現
 * 實現原理是，相同引數的方法，一段時間內，有且僅能執行一次。透過這樣的方式，保證冪等性。
 *
 * 使用場景：例如說，使用者快速的雙擊了某個按鈕，前端沒有禁用該按鈕，導致傳送了兩次重複的請求。
 *
 * 和 it4alla/idempotent 元件的差異點，主要體現在兩點：
 *  1. 我們去掉了 @Idempotent 註解的 delKey 屬性。原因是，本質上 delKey 為 true 時，實現的是分散式鎖的能力
 * 此時，我們偏向使用 Lock4j 元件。原則上，一個元件只提供一種單一的能力。
 *  2. 考慮到元件的通用性，我們並未像 it4alla/idempotent 元件一樣使用 Redisson RMap 結構，而是直接使用 Redis 的 String 資料格式。
 */
package cn.iocoder.yudao.framework.idempotent;
