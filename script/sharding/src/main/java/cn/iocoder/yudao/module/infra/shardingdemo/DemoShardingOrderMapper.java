package cn.iocoder.yudao.module.infra.shardingdemo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.baomidou.dynamic.datasource.annotation.DS;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 分庫分表示例訂單 Mapper
 *
 * 在 Mapper 上新增 @DS 註解，保證邏輯表 demo_sharding_order 的 SQL 都使用 sharding 資料來源
 *
 * @author 芋道原始碼
 */
@Mapper
@DS(DemoShardingOrderMapper.DATA_SOURCE)
public interface DemoShardingOrderMapper extends BaseMapperX<DemoShardingOrderDO> {

    /**
     * 分庫分表的資料來源名，對應 spring.datasource.dynamic.datasource.sharding 設定項
     */
    String DATA_SOURCE = "sharding";

    default List<DemoShardingOrderDO> selectListByUserId(Long userId) {
        return selectList(new LambdaQueryWrapperX<DemoShardingOrderDO>()
                .eq(DemoShardingOrderDO::getUserId, userId)
                .orderByDesc(DemoShardingOrderDO::getId));
    }

    default PageResult<DemoShardingOrderDO> selectPage(PageParam pageParam, Long userId) {
        return selectPage(pageParam, new LambdaQueryWrapperX<DemoShardingOrderDO>()
                .eqIfPresent(DemoShardingOrderDO::getUserId, userId) // 有 userId 時只查詢一個分片，否則查詢全部分片後歸併
                .orderByDesc(DemoShardingOrderDO::getId));
    }

}
