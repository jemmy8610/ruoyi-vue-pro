package cn.iocoder.yudao.framework.banner.core;

import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.util.ClassUtils;

import java.util.concurrent.TimeUnit;

/**
 * 專案啟動成功後，提供文件相關的地址
 *
 * @author 芋道原始碼
 */
@Slf4j
public class BannerApplicationRunner implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) {
        ThreadUtil.execute(() -> {
            ThreadUtil.sleep(1, TimeUnit.SECONDS); // 延遲 1 秒，保證輸出到結尾
            log.info("\n----------------------------------------------------------\n\t" +
                            "專案啟動成功！\n\t" +
                            "介面文件: \t{} \n\t" +
                            "開發文件: \t{} \n\t" +
                            "影片教程: \t{} \n" +
                            "----------------------------------------------------------",
                    "https://doc.iocoder.cn/api-doc/",
                    "https://doc.iocoder.cn",
                    "https://t.zsxq.com/02Yf6M7Qn");

            // 工作流
            if (isNotPresent("cn.iocoder.yudao.module.bpm.framework.flowable.config.BpmFlowableConfiguration")) {
                System.out.println("[工作流模組 yudao-module-bpm - 已禁用][參考 https://doc.iocoder.cn/bpm/ 開啟]");
            }
            // 支付平台
            if (isNotPresent("cn.iocoder.yudao.module.pay.framework.pay.config.PayConfiguration")) {
                System.out.println("[支付系統 yudao-module-pay - 已禁用][參考 https://doc.iocoder.cn/pay/build/ 開啟]");
            }
            // 資料報表
            if (isNotPresent("cn.iocoder.yudao.module.report.framework.security.config.SecurityConfiguration")) {
                System.out.println("[報表模組 yudao-module-report - 已禁用][參考 https://doc.iocoder.cn/report/ 開啟]");
            }
            // 微信公眾號
            if (isNotPresent("cn.iocoder.yudao.module.mp.framework.mp.config.MpConfiguration")) {
                System.out.println("[微信公眾號 yudao-module-mp - 已禁用][參考 https://doc.iocoder.cn/mp/build/ 開啟]");
            }
            // 商城系統
            if (isNotPresent("cn.iocoder.yudao.module.trade.framework.web.config.TradeWebConfiguration")) {
                System.out.println("[商城系統 yudao-module-mall - 已禁用][參考 https://doc.iocoder.cn/mall/build/ 開啟]");
            }
            // ERP 系統
            if (isNotPresent("cn.iocoder.yudao.module.erp.framework.web.config.ErpWebConfiguration")) {
                System.out.println("[ERP 系統 yudao-module-erp - 已禁用][參考 https://doc.iocoder.cn/erp/build/ 開啟]");
            }
            // WMS 倉庫管理系統
            if (isNotPresent("cn.iocoder.yudao.module.wms.framework.web.config.WmsWebConfiguration")) {
                System.out.println("[WMS 倉庫管理系統 yudao-module-wms - 已禁用][參考 https://doc.iocoder.cn/wms/build/ 開啟]");
            }
            // CRM 系統
            if (isNotPresent("cn.iocoder.yudao.module.crm.framework.web.config.CrmWebConfiguration")) {
                System.out.println("[CRM 系統 yudao-module-crm - 已禁用][參考 https://doc.iocoder.cn/crm/build/ 開啟]");
            }
            // MES 系統
            if (isNotPresent("cn.iocoder.yudao.module.mes.framework.web.config.MesWebConfiguration")) {
                System.out.println("[MES 系統 yudao-module-mes - 已禁用][參考 https://doc.iocoder.cn/mes/build/ 開啟]");
            }
            // HRM 人力資源管理系統
            if (isNotPresent("cn.iocoder.yudao.module.hrm.framework.web.config.HrmWebConfiguration")) {
                System.out.println("[HRM 人力資源管理系統 yudao-module-hrm - 已禁用][參考 https://doc.iocoder.cn/hrm/build/ 開啟]");
            }
            // FMS 財務管理系統
            if (isNotPresent("cn.iocoder.yudao.module.fms.framework.web.config.FmsWebConfiguration")) {
                System.out.println("[FMS 財務管理系統 yudao-module-fms - 已禁用][參考 https://doc.iocoder.cn/fms/build/ 開啟]");
            }
            // PMS 系統
            if (isNotPresent("cn.iocoder.yudao.module.pms.framework.web.config.PmsWebConfiguration")) {
                System.out.println("[PMS 專案管理系統 yudao-module-pms - 已禁用][參考 https://doc.iocoder.cn/pms/build/ 開啟]");
            }
            // OA 辦公自動化
            if (isNotPresent("cn.iocoder.yudao.module.oa.framework.config.OaProperties")) {
                System.out.println("[OA 協同辦公 yudao-module-oa - 已禁用][參考 https://doc.iocoder.cn/oa/build/ 開啟]");
            }
            // AI 大模型
            if (isNotPresent("cn.iocoder.yudao.module.ai1.framework.web.config.AiWebConfiguration")) {
                System.out.println("[AI Agent 平台（SpringAI） yudao-module-ai1-springai - 已禁用][參考 https://doc.iocoder.cn/ai/build/ 開啟]");
            }
            // IoT 物聯網
            if (isNotPresent("cn.iocoder.yudao.module.iot.framework.web.config.IotWebConfiguration")) {
                System.out.println("[IoT 物聯網 yudao-module-iot - 已禁用][參考 https://doc.iocoder.cn/iot/build/ 開啟]");
            }
            // IM 即時通訊
            if (isNotPresent("cn.iocoder.yudao.module.im.framework.web.config.ImWebConfiguration")) {
                System.out.println("[IM 即時通訊 yudao-module-im - 已禁用][參考 https://doc.iocoder.cn/im/build/ 開啟]");
            }
        });
    }

    private static boolean isNotPresent(String className) {
        return !ClassUtils.isPresent(className, ClassUtils.getDefaultClassLoader());
    }

}
