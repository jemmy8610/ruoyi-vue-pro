/**
 * 1. 排程任務，採用 Quartz 實現程序內的任務執行。
 * 考慮到高可用，使用 Quartz 自帶的 MySQL 叢集方案。
 *
 * 2. 非同步任務，採用 Spring Async 非同步執行。
 */
package cn.iocoder.yudao.framework.quartz;
