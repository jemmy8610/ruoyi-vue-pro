/**
 * 多租戶，支援如下層面：
 * 1. DB：基於 MyBatis Plus 多租戶的功能實現。
 * 2. Redis：透過在 Redis Key 上拼接租戶編號的方式，進行隔離。
 * 3. Web：請求 HTTP API 時，解析 Header 的 tenant-id 租戶編號，新增到租戶上下文。
 * 4. Security：驗證目前登陸的使用者，是否越權訪問其它租戶的資料。
 * 5. Job：在 JobHandler 執行任務時，會按照每個租戶，都獨立並行執行一次。
 * 6. MQ：在 Producer 傳送訊息時，Header 帶上 tenant-id 租戶編號；在 Consumer 消費訊息時，將 Header 的 tenant-id 租戶編號，新增到租戶上下文。
 * 7. Async：非同步需要保證 ThreadLocal 的傳遞性，透過使用阿里開源的 TransmittableThreadLocal 實現。相關的改造點，可見：
 *      1）Spring Async：
 *          {@link cn.iocoder.yudao.framework.quartz.config.YudaoAsyncAutoConfiguration#threadPoolTaskExecutorBeanPostProcessor()}
 *      2）Spring Security：
 *          TransmittableThreadLocalSecurityContextHolderStrategy
 *          和 YudaoSecurityAutoConfiguration#securityContextHolderMethodInvokingFactoryBean() 方法
 *
 */
package cn.iocoder.yudao.framework.tenant;
