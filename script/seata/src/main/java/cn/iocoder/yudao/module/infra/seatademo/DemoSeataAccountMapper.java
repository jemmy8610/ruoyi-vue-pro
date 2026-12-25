package cn.iocoder.yudao.module.infra.seatademo;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 分散式事務示例帳戶 Mapper
 *
 * 在 Mapper 上新增 @DS 註解，保證 demo_seata_account 表的 SQL 都使用 seata_account 資料來源
 *
 * @author 芋道原始碼
 */
@Mapper
@DS(DemoSeataAccountMapper.DATA_SOURCE)
public interface DemoSeataAccountMapper extends BaseMapperX<DemoSeataAccountDO> {

    /**
     * 帳戶庫的資料來源名，對應 spring.datasource.dynamic.datasource.seata_account 設定項
     */
    String DATA_SOURCE = "seata_account";

    default DemoSeataAccountDO selectByUserId(Long userId) {
        return selectOne(DemoSeataAccountDO::getUserId, userId);
    }

    /**
     * 扣減餘額
     *
     * @param userId 使用者編號
     * @param amount 扣減金額，必須大於 0
     * @return 更新條數；餘額不足或帳戶不存在時為 0
     */
    default int updateBalanceDecr(Long userId, Integer amount) {
        LambdaUpdateWrapper<DemoSeataAccountDO> updateWrapper = new LambdaUpdateWrapper<DemoSeataAccountDO>()
                .setDecrBy(DemoSeataAccountDO::getBalance, amount)
                .eq(DemoSeataAccountDO::getUserId, userId)
                .ge(DemoSeataAccountDO::getBalance, amount); // 條件扣減：餘額足夠才更新，避免扣成負數
        return update(null, updateWrapper);
    }

}
