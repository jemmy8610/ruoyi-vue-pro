package cn.iocoder.yudao.module.system.dal.mysql.oauth2;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2RefreshTokenDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * OAuth2 重新整理令牌 Mapper
 *
 * @author 芋道原始碼
 */
@Mapper
public interface OAuth2RefreshTokenMapper extends BaseMapperX<OAuth2RefreshTokenDO> {

    default int deleteByRefreshToken(String refreshToken) {
        return delete(new LambdaQueryWrapperX<OAuth2RefreshTokenDO>()
                .eq(OAuth2RefreshTokenDO::getRefreshToken, refreshToken));
    }

    @TenantIgnore // 獲取 token 的時候，需要忽略租戶編號。原因是：一些場景下，可能不會傳遞 tenant-id 請求頭，例如說檔案上傳、積木報表等等
    default OAuth2RefreshTokenDO selectByRefreshToken(String refreshToken) {
        return selectOne(OAuth2RefreshTokenDO::getRefreshToken, refreshToken);
    }

    /**
     * 獲得多個使用者的重新整理令牌，用於批次撤銷令牌
     *
     * 只查編號、重新整理令牌，其它欄位為空：呼叫方按編號刪除記錄，並用重新整理令牌值清理 Redis 快取
     *
     * @param userIds 使用者編號集合
     * @param userType 使用者型別
     * @return 只含編號、重新整理令牌的重新整理令牌列表
     */
    default List<OAuth2RefreshTokenDO> selectListByUserIdsAndUserType(Collection<Long> userIds, Integer userType) {
        return selectList(new LambdaQueryWrapperX<OAuth2RefreshTokenDO>()
                .select(OAuth2RefreshTokenDO::getId, OAuth2RefreshTokenDO::getRefreshToken)
                .in(OAuth2RefreshTokenDO::getUserId, userIds)
                .eq(OAuth2RefreshTokenDO::getUserType, userType));
    }

    /**
     * 物理刪除指定過期時間之前的重新整理令牌
     *
     * @param expiresTime 最大時間
     * @param limit       刪除條數，防止一次刪除太多
     * @return 刪除條數
     */
    @Delete("${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@deleteBatchByLessThan('system_oauth2_refresh_token', 'expires_time', 'expiresTime', 'limit')}")
    Integer deleteByExpiresTimeLt(@Param("expiresTime") LocalDateTime expiresTime, @Param("limit") Integer limit);
}
