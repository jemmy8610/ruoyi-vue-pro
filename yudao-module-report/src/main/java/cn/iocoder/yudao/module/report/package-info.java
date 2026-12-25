/**
 * report 模組，主要實現資料視覺化報表等功能：
 * 1. 基於「積木報表」實現，列印設計、報表設計、圖形設計、大屏設計等。URL 字首是 /jmreport，表名字首是 jimu_
 *
 * 由於「積木報表」的大屏設計器需要收費，後續會自研，對應的是：
 * 1. Controller URL：以 /report/ 開頭，避免和其它 Module 衝突
 * 2. DataObject 表名：以 report_ 開頭，方便在資料庫中區分
 */
package cn.iocoder.yudao.module.report;
