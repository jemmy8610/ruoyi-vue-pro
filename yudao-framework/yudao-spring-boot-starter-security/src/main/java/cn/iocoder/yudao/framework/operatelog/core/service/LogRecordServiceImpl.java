package cn.iocoder.yudao.framework.operatelog.core.service;

import cn.iocoder.yudao.framework.common.biz.system.logger.OperateLogCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.util.monitor.TracerUtils;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import com.mzt.logapi.beans.LogRecord;
import com.mzt.logapi.service.ILogRecordService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 操作日誌 ILogRecordService 實現類
 *
 * 基於 {@link OperateLogCommonApi} 實現，記錄操作日誌
 *
 * @author HUIHUI
 */
@Slf4j
public class LogRecordServiceImpl implements ILogRecordService {

    @Resource
    private OperateLogCommonApi operateLogApi;

    @Override
    public void record(LogRecord logRecord) {
        OperateLogCreateReqDTO reqDTO = new OperateLogCreateReqDTO();
        try {
            // 1.1 補全鏈路資訊
            reqDTO.setTraceId(TracerUtils.getTraceId());
            // 1.2 補充使用者資訊
            fillUserFields(reqDTO);
            // 1.3 補全模組資訊
            fillModuleFields(reqDTO, logRecord);
            // 1.4 補全請求資訊
            fillRequestFields(reqDTO);

            // 2. 非同步記錄日誌
            operateLogApi.createOperateLogAsync(reqDTO);
        } catch (Throwable ex) {
            // 由於 @Async 非同步呼叫，這裡列印下日誌，更容易跟進
            log.error("[record][url({}) log({}) 發生異常]", reqDTO.getRequestUrl(), reqDTO, ex);
        }
    }

    private static void fillUserFields(OperateLogCreateReqDTO reqDTO) {
        // 使用 SecurityFrameworkUtils。因為要考慮，rpc、mq、job，它其實不是 web；
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return;
        }
        reqDTO.setUserId(loginUser.getId()).setUserType(loginUser.getUserType());
    }

    public static void fillModuleFields(OperateLogCreateReqDTO reqDTO, LogRecord logRecord) {
        reqDTO.setType(logRecord.getType()) // 大模組型別，例如：CRM 客戶
                .setSubType(logRecord.getSubType()) // 操作名稱，例如：轉移客戶
                .setBizId(Long.parseLong(logRecord.getBizNo())) // 業務編號，例如：客戶編號
                .setAction(logRecord.getAction()) // 操作內容，例如：修改編號為 1 的使用者資訊，將性別從男改成女，將姓名從芋道改成原始碼。
                .setExtra(logRecord.getExtra()); // 拓展欄位，有些複雜的業務，需要記錄一些欄位 ( JSON 格式 )，例如說，記錄訂單編號，{ orderId: "1"}
    }

    private static void fillRequestFields(OperateLogCreateReqDTO reqDTO) {
        // 獲得 Request 物件
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null) {
            return;
        }
        // 補全請求資訊
        reqDTO.setRequestMethod(request.getMethod()).setRequestUrl(request.getRequestURI())
                .setUserIp(ServletUtils.getClientIP(request))
                .setUserAgent(ServletUtils.getUserAgent(request));
    }

    @Override
    public List<LogRecord> queryLog(String bizNo, String type) {
        throw new UnsupportedOperationException("使用 OperateLogApi 進行操作日誌的查詢");
    }

    @Override
    public List<LogRecord> queryLogByBizNo(String bizNo, String type, String subType) {
        throw new UnsupportedOperationException("使用 OperateLogApi 進行操作日誌的查詢");
    }

}