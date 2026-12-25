package cn.iocoder.yudao.module.system.dal.mysql.oauth2;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2CodeDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.List;

/**
 * OAuth2 授權碼 Mapper
 *
 * @author 芋道原始碼
 */
@Mapper
public interface OAuth2CodeMapper extends BaseMapperX<OAuth2CodeDO> {

    default OAuth2CodeDO selectByCode(String code) {
        return selectOne(OAuth2CodeDO::getCode, code);
    }

    /**
     * 獲得多個使用者的授權碼，用於批次撤銷權杖
     *
     * 只查編號，其它欄位為空：呼叫方只按編號刪除記錄
     *
     * @param userIds 使用者編號集合
     * @param userType 使用者型別
     * @return 只含編號的授權碼列表
     */
    default List<OAuth2CodeDO> selectListByUserIdsAndUserType(Collection<Long> userIds, Integer userType) {
        return selectList(new LambdaQueryWrapperX<OAuth2CodeDO>()
                .select(OAuth2CodeDO::getId)
                .in(OAuth2CodeDO::getUserId, userIds)
                .eq(OAuth2CodeDO::getUserType, userType));
    }

}
