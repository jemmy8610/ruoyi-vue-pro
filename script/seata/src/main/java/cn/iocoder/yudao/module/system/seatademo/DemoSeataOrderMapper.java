package cn.iocoder.yudao.module.system.seatademo;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import com.baomidou.dynamic.datasource.annotation.DS;
import org.apache.ibatis.annotations.Mapper;

/**
 * 分散式事務示例訂單 Mapper
 *
 * 在 Mapper 上新增 @DS 註解，保證 demo_seata_order 表的 SQL 都使用 seata_order 資料來源
 *
 * @author 芋道原始碼
 */
@Mapper
@DS(DemoSeataOrderMapper.DATA_SOURCE)
public interface DemoSeataOrderMapper extends BaseMapperX<DemoSeataOrderDO> {

    /**
     * 訂單庫的資料來源名，對應 spring.datasource.dynamic.datasource.seata_order 設定項
     */
    String DATA_SOURCE = "seata_order";

}
