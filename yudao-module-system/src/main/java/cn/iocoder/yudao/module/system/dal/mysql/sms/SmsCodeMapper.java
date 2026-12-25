package cn.iocoder.yudao.module.system.dal.mysql.sms;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsCodeDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 手機驗證碼 Mapper
 *
 * @author 芋道原始碼
 */
@Mapper
public interface SmsCodeMapper extends BaseMapperX<SmsCodeDO> {

    /**
     * 獲得手機號碼的最後一個手機驗證碼
     *
     * @param mobile 手機號碼
     * @param scene 傳送場景，選填
     * @param code 驗證碼 選填
     * @return 手機驗證碼
     */
    default SmsCodeDO selectLastByMobile(String mobile, String code, Integer scene) {
        return selectFirstOne(new LambdaQueryWrapperX<SmsCodeDO>()
                .eq(SmsCodeDO::getMobile, mobile)
                .eq(scene != null, SmsCodeDO::getScene, scene)
                .eq(code != null, SmsCodeDO::getCode, code)
                .orderByDesc(SmsCodeDO::getId));
    }

    default int updateByIdAndUsed(Long id, Boolean whereUsed, SmsCodeDO updateObj) {
        return update(updateObj, new LambdaQueryWrapperX<SmsCodeDO>()
                .eq(SmsCodeDO::getId, id)
                .eq(SmsCodeDO::getUsed, whereUsed));
    }

}
