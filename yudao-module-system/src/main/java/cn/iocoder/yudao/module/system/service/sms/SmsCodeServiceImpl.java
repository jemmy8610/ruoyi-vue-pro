package cn.iocoder.yudao.module.system.service.sms;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeSendReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeUseReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeValidateReqDTO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsCodeDO;
import cn.iocoder.yudao.module.system.dal.mysql.sms.SmsCodeMapper;
import cn.iocoder.yudao.module.system.dal.redis.sms.SmsCodeRedisDAO;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import cn.iocoder.yudao.module.system.framework.sms.config.SmsCodeProperties;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;

import static cn.hutool.core.util.RandomUtil.randomInt;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.date.DateUtils.isToday;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;

/**
 * 簡訊驗證碼 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class SmsCodeServiceImpl implements SmsCodeService {

    @Resource
    private SmsCodeMapper smsCodeMapper;

    @Resource
    private SmsCodeRedisDAO smsCodeRedisDAO;

    @Resource
    private SmsSendService smsSendService;

    @Resource
    private SmsCodeProperties smsCodeProperties;

    @Override
    public void sendSmsCode(SmsCodeSendReqDTO reqDTO) {
        SmsSceneEnum sceneEnum = SmsSceneEnum.getCodeByScene(reqDTO.getScene());
        Assert.notNull(sceneEnum, "驗證碼場景({}) 查詢不到配置", reqDTO.getScene());
        // 建立驗證碼
        String code = createSmsCode(reqDTO.getMobile(), reqDTO.getScene(), reqDTO.getCreateIp());
        // 傳送驗證碼
        smsSendService.sendSingleSms(reqDTO.getMobile(), null, null,
                sceneEnum.getTemplateCode(), MapUtil.of("code", code));
    }

    /**
     * 驗證傳送限制後生成驗證碼並落庫，不負責傳送簡訊
     *
     * 依次驗證：同手機號碼同場景的傳送間隔、同手機號碼當天的傳送總量、同 IP 當天與目前小時的傳送量。
     * IP 額度在 Redis 中預佔，後一項超限時歸還前一項
     *
     * @param mobile 手機號碼
     * @param scene 傳送場景
     * @param ip 傳送 IP
     * @return 驗證碼
     */
    private String createSmsCode(String mobile, Integer scene, String ip) {
        // 驗證傳送間隔：按手機號碼 + 場景，避免剛發過登入驗證碼時擋住註冊、找回密碼等其它場景
        SmsCodeDO lastSmsCode = smsCodeMapper.selectLastByMobile(mobile, null, null);
        SmsCodeDO lastSceneSmsCode = lastSmsCode;
        if (lastSmsCode != null && ObjUtil.notEqual(lastSmsCode.getScene(), scene)) { // 最後一條是其它場景，才需要單獨查詢本場景
            lastSceneSmsCode = smsCodeMapper.selectLastByMobile(mobile, null, scene);
        }
        if (lastSceneSmsCode != null
                && LocalDateTimeUtil.between(lastSceneSmsCode.getCreateTime(), LocalDateTime.now()).toMillis()
                        < smsCodeProperties.getSendFrequency().toMillis()) { // 傳送過於頻繁
            throw exception(SMS_CODE_SEND_TOO_FAST);
        }
        // 驗證當天傳送上限：按手機號碼計數，不區分場景，避免切換場景繞過
        if (lastSmsCode != null && isToday(lastSmsCode.getCreateTime()) // 必須是今天，才能計算超過當天的上限
                && lastSmsCode.getTodayIndex() >= smsCodeProperties.getSendMaximumQuantityPerDay()) { // 超過當天傳送的上限。
            throw exception(SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_DAY);
        }
        // 驗證 IP 跨手機號碼的傳送數量，手機號碼驗證透過後才佔用額度：先佔當日額度，再佔目前小時額度
        LocalDateTime now = LocalDateTime.now();
        if (!smsCodeRedisDAO.tryReserveSendIpDayCount(ip, now, smsCodeProperties.getSendMaximumQuantityPerIpPerDay())) {
            throw exception(SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_DAY);
        }
        if (!smsCodeRedisDAO.tryReserveSendIpHourCount(ip, now, smsCodeProperties.getSendMaximumQuantityPerIpPerHour())) {
            // 小時超限時未傳送，歸還已佔用的當日額度
            smsCodeRedisDAO.releaseSendIpDayCount(ip, now);
            throw exception(SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_HOUR);
        }

        // 建立驗證碼記錄
        String code = String.format("%0" + smsCodeProperties.getEndCode().toString().length() + "d",
                randomInt(smsCodeProperties.getBeginCode(), smsCodeProperties.getEndCode() + 1));
        SmsCodeDO newSmsCode = SmsCodeDO.builder().mobile(mobile).code(code).scene(scene)
                .todayIndex(lastSmsCode != null && isToday(lastSmsCode.getCreateTime()) ? lastSmsCode.getTodayIndex() + 1 : 1)
                .createIp(ip).used(false).build();
        smsCodeMapper.insert(newSmsCode);
        return code;
    }

    @Override
    public void useSmsCode(SmsCodeUseReqDTO reqDTO) {
        // 檢測驗證碼是否有效
        SmsCodeDO lastSmsCode = validateSmsCode0(reqDTO.getMobile(), reqDTO.getCode(), reqDTO.getScene());
        // 使用驗證碼：按未使用條件原子認領，併發使用同一驗證碼時只有一個請求更新成功，其餘按已使用處理
        int updateCount = smsCodeMapper.updateByIdAndUsed(lastSmsCode.getId(), false, SmsCodeDO.builder()
                .used(true).usedTime(LocalDateTime.now()).usedIp(reqDTO.getUsedIp()).build());
        if (updateCount == 0) {
            throw exception(SMS_CODE_USED);
        }
    }

    @Override
    public void validateSmsCode(SmsCodeValidateReqDTO reqDTO) {
        validateSmsCode0(reqDTO.getMobile(), reqDTO.getCode(), reqDTO.getScene());
    }

    /**
     * 驗證驗證碼，只看同手機號碼、同場景的最後一條，不標記為已使用
     *
     * 每次驗證先預佔一次次數：驗證正確時歸還，錯誤時保留，累計達到上限後該驗證碼作廢
     *
     * @param mobile 手機號碼
     * @param code 使用者輸入的驗證碼
     * @param scene 傳送場景
     * @return 驗證透過的驗證碼記錄
     */
    private SmsCodeDO validateSmsCode0(String mobile, String code, Integer scene) {
        // 獲得最後一個驗證碼，只有最後一個驗證碼有效，避免錯誤次數分散到歷史驗證碼上
        SmsCodeDO lastSmsCode = smsCodeMapper.selectLastByMobile(mobile, null, scene);
        // 若驗證碼不存在，丟擲異常
        if (lastSmsCode == null) {
            throw exception(SMS_CODE_NOT_FOUND);
        }
        // 超過時間
        if (LocalDateTimeUtil.between(lastSmsCode.getCreateTime(), LocalDateTime.now()).toMillis()
                >= smsCodeProperties.getExpireTimes().toMillis()) { // 驗證碼已過期
            throw exception(SMS_CODE_EXPIRED);
        }
        // 判斷驗證碼是否已被使用
        if (Boolean.TRUE.equals(lastSmsCode.getUsed())) {
            throw exception(SMS_CODE_USED);
        }
        // 預佔一次驗證次數，達到錯誤上限後驗證碼作廢
        if (!smsCodeRedisDAO.tryReserveValidateCount(lastSmsCode.getId(),
                smsCodeProperties.getValidateMaximumQuantity(), smsCodeProperties.getExpireTimes())) {
            throw exception(SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY);
        }
        // 驗證驗證碼：錯誤時保留本次次數；正確時歸還，正確驗證不消耗次數
        // DONE @AI：改用 ObjUtil.notEqual 去掉取反；目前 Hutool 5 的 StrUtil 無 notEquals，兩者對 String 的空值語義一致
        if (ObjUtil.notEqual(lastSmsCode.getCode(), code)) {
            throw exception(SMS_CODE_NOT_FOUND);
        }
        smsCodeRedisDAO.releaseValidateCount(lastSmsCode.getId());
        return lastSmsCode;
    }

}
