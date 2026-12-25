/**
 * 對於工具類的選擇，優先查詢 Hutool 中有沒對應的方法
 * 如果沒有，則自己封裝對應的工具類，以 Utils 結尾，用於區分
 *
 * ps：如果擔心 Hutool 存在坑的問題，可以閱讀 Hutool 的實現原始碼，以確保可靠性。並且，可以補充相關的單元測試。
 */
package cn.iocoder.yudao.framework.common.util;
