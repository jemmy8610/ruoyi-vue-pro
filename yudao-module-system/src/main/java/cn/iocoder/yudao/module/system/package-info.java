/**
 * system 模組下，我們放通用業務，支撐上層的核心業務。
 * 例如說：使用者、部門、許可權、資料字典等等
 *
 * 1. Controller URL：以 /system/ 開頭，避免和其它 Module 衝突
 * 2. DataObject 表名：以 system_ 開頭，方便在資料庫中區分
 */
package cn.iocoder.yudao.module.system;
