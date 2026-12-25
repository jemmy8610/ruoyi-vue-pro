package cn.iocoder.yudao.server.controller;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_IMPLEMENTED;

/**
 * 預設 Controller，解決部分 module 未開啟時的 404 提示。
 * 例如說，/bpm/** 路徑，工作流
 *
 * @author 芋道原始碼
 */
@RestController
@Slf4j
public class DefaultController {

    @RequestMapping("/admin-api/bpm/**")
    public CommonResult<Boolean> bpm404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[工作流模組 yudao-module-bpm - 已禁用][參考 https://doc.iocoder.cn/bpm/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/pay/**"})
    public CommonResult<Boolean> pay404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[支付模組 yudao-module-pay - 已禁用][參考 https://doc.iocoder.cn/pay/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/report/**"})
    public CommonResult<Boolean> report404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[報表模組 yudao-module-report - 已禁用][參考 https://doc.iocoder.cn/report/ 開啟]");
    }

    @RequestMapping("/admin-api/mp/**")
    public CommonResult<Boolean> mp404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[微信公眾號 yudao-module-mp - 已禁用][參考 https://doc.iocoder.cn/mp/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/product/**", // 商品中心
            "/admin-api/trade/**", // 交易中心
            "/admin-api/promotion/**" }) // 營銷中心
    public CommonResult<Boolean> mall404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[商城系統 yudao-module-mall - 已禁用][參考 https://doc.iocoder.cn/mall/build/ 開啟]");
    }

    @RequestMapping("/admin-api/erp/**")
    public CommonResult<Boolean> erp404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[ERP 模組 yudao-module-erp - 已禁用][參考 https://doc.iocoder.cn/erp/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/wms/**"})
    public CommonResult<Boolean> wms404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[WMS 倉庫管理系統 yudao-module-wms - 已禁用][參考 https://doc.iocoder.cn/wms/build/ 開啟]");
    }

    @RequestMapping("/admin-api/crm/**")
    public CommonResult<Boolean> crm404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[CRM 模組 yudao-module-crm - 已禁用][參考 https://doc.iocoder.cn/crm/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/mes/**"})
    public CommonResult<Boolean> mes404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[MES 系統 yudao-module-mes - 已禁用][參考 https://doc.iocoder.cn/mes/build/ 開啟]");
    }

    @RequestMapping("/admin-api/hrm/**")
    public CommonResult<Boolean> hrm404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[HRM 人力資源管理系統 yudao-module-hrm - 已禁用][參考 https://doc.iocoder.cn/hrm/build/ 開啟]");
    }

    @RequestMapping("/admin-api/fms/**")
    public CommonResult<Boolean> fms404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[FMS 財務管理系統 yudao-module-fms - 已禁用][參考 https://doc.iocoder.cn/fms/build/ 開啟]");
    }

    @RequestMapping("/admin-api/pms/**")
    public CommonResult<Boolean> pms404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[PMS 專案管理系統 yudao-module-pms - 已禁用][參考 https://doc.iocoder.cn/pms/build/ 開啟]");
    }

    @RequestMapping("/admin-api/oa/**")
    public CommonResult<Boolean> oa404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[OA 協同辦公 yudao-module-oa - 已禁用][參考 https://doc.iocoder.cn/oa/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/ai1/**"})
    public CommonResult<Boolean> ai404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[AI Agent 平台（SpringAI） yudao-module-ai1-springai - 已禁用][參考 https://doc.iocoder.cn/ai/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/iot/**"})
    public CommonResult<Boolean> iot404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[IoT 物聯網 yudao-module-iot - 已禁用][參考 https://doc.iocoder.cn/iot/build/ 開啟]");
    }

    @RequestMapping(value = { "/admin-api/im/**"})
    public CommonResult<Boolean> im404() {
        return CommonResult.error(NOT_IMPLEMENTED.getCode(),
                "[IM 即時通訊 yudao-module-im - 已禁用][參考 https://doc.iocoder.cn/im/build/ 開啟]");
    }

    /**
     * 測試介面：列印 query、header、body
     */
    @RequestMapping(value = { "/test" })
    @PermitAll
    public CommonResult<Boolean> test(HttpServletRequest request) {
        // 列印查詢引數
        log.info("Query: {}", ServletUtils.getParamMap(request));
        // 列印請求頭
        log.info("Header: {}", ServletUtils.getHeaderMap(request));
        // 列印請求體
        log.info("Body: {}", ServletUtils.getBody(request));
        return CommonResult.success(true);
    }

}
