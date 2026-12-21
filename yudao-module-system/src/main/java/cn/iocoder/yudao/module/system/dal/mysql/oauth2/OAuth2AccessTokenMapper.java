package cn.iocoder.yudao.module.system.dal.mysql.oauth2;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.token.OAuth2AccessTokenPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * OAuth2 訪問令牌 Mapper
 *
 * @author 芋道原始碼
 */
@Mapper
public interface OAuth2AccessTokenMapper extends BaseMapperX<OAuth2AccessTokenDO> {

    @TenantIgnore // 獲取 token 的時候，需要忽略租戶編號。原因是：一些場景下，可能不會傳遞 tenant-id 請求頭，例如說檔案上傳、積木報表等等
    default OAuth2AccessTokenDO selectByAccessToken(String accessToken) {
        return selectOne(OAuth2AccessTokenDO::getAccessToken, accessToken);
    }

    default List<OAuth2AccessTokenDO> selectListByRefreshToken(String refreshToken) {
        return selectList(OAuth2AccessTokenDO::getRefreshToken, refreshToken);
    }

    default PageResult<OAuth2AccessTokenDO> selectPage(OAuth2AccessTokenPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<OAuth2AccessTokenDO>()
                .eqIfPresent(OAuth2AccessTokenDO::getUserId, reqVO.getUserId())
                .eqIfPresent(OAuth2AccessTokenDO::getUserType, reqVO.getUserType())
                .likeIfPresent(OAuth2AccessTokenDO::getClientId, reqVO.getClientId())
                .gt(OAuth2AccessTokenDO::getExpiresTime, LocalDateTime.now())
                .orderByDesc(OAuth2AccessTokenDO::getId));
    }

    default List<OAuth2AccessTokenDO> selectListByUserIdAndUserType(Long userId, Integer userType) {
        return selectList(OAuth2AccessTokenDO::getUserId, userId,
                OAuth2AccessTokenDO::getUserType, userType);
    }

    /**
     * 獲得多個使用者的訪問令牌，用於批次撤銷令牌
     *
     * 只查編號、訪問令牌、重新整理令牌，其它欄位為空：呼叫方按編號刪除記錄，並用兩種令牌值清理 Redis 快取
     *
     * @param userIds 使用者編號集合
     * @param userType 使用者型別
     * @return 只含編號、訪問令牌、重新整理令牌的訪問令牌列表
     */
    default List<OAuth2AccessTokenDO> selectListByUserIdsAndUserType(Collection<Long> userIds, Integer userType) {
        return selectList(new LambdaQueryWrapperX<OAuth2AccessTokenDO>()
                .select(OAuth2AccessTokenDO::getId, OAuth2AccessTokenDO::getAccessToken, OAuth2AccessTokenDO::getRefreshToken)
                .in(OAuth2AccessTokenDO::getUserId, userIds)
                .eq(OAuth2AccessTokenDO::getUserType, userType));
    }

    /**
     * 物理刪除指定過期時間之前的訪問令牌
     *
     * @param expiresTime 最大時間
     * @param limit       刪除條數，防止一次刪除太多
     * @return 刪除條數
     */
    @Delete("${@cn.iocoder.yudao.framework.mybatis.core.util.SqlDialectUtils@deleteBatchByLessThan('system_oauth2_access_token', 'expires_time', 'expiresTime', 'limit')}")
    Integer deleteByExpiresTimeLt(@Param("expiresTime") LocalDateTime expiresTime, @Param("limit") Integer limit);

}
