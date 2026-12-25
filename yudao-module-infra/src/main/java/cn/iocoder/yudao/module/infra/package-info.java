/**
 * infra 模組，主要提供兩塊能力：
 * 1. 我們放基礎設施的運維與管理，支撐上層的通用與核心業務。 例如說：排程任務的管理、伺服器的資訊等等
 * 2. 研發工具，提升研發效率與質量。 例如說：程式碼產生器、介面文件等等
 *
 * 1. Controller URL：以 /infra/ 開頭，避免和其它 Module 衝突
 * 2. DataObject 表名：以 infra_ 開頭，方便在資料庫中區分
 */
package cn.iocoder.yudao.module.infra;
