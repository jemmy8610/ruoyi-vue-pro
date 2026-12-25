package cn.iocoder.yudao.module.infra.shardingdemo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.baomidou.dynamic.datasource.annotation.DS;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.List;

/**
 * 分庫分表示例訂單 Service
 *
 * 1. 帶 userId（分片鍵）的方法，只路由到一個物理庫的一張物理表
 * 2. 不帶 userId 的方法，會查詢全部 4 個物理節點，再由 ShardingSphere 歸併結果
 *
 * @author 芋道原始碼
 */
@Service
@DS(DemoShardingOrderMapper.DATA_SOURCE) // 先切換到 sharding 資料來源，再開啟 @Transactional 事務
@RequiredArgsConstructor // 使用構造方法注入，避免 JDK 8 與 JDK 17+ 分支的 @Resource 包名不同
public class DemoShardingOrderService {

    private final DemoShardingOrderMapper demoShardingOrderMapper;

    @Transactional(rollbackFor = Exception.class) // 同一個 userId 只在一個物理庫，所以是單庫的本地事務
    public Long createOrder(Long userId, String name) {
        Assert.notNull(userId, "使用者編號（分片鍵）不能為空");
        DemoShardingOrderDO order = DemoShardingOrderDO.builder().userId(userId).name(name).build();
        demoShardingOrderMapper.insert(order);
        return order.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public int updateOrderName(Long userId, Long id, String name) {
        Assert.notNull(userId, "使用者編號（分片鍵）不能為空");
        // 更新條件帶上分片鍵；更新內容不包含 userId，分片鍵建立後不允許修改
        DemoShardingOrderDO updateObj = DemoShardingOrderDO.builder().name(name).build();
        return demoShardingOrderMapper.update(updateObj, new LambdaQueryWrapperX<DemoShardingOrderDO>()
                .eq(DemoShardingOrderDO::getUserId, userId)
                .eq(DemoShardingOrderDO::getId, id));
    }

    @Transactional(rollbackFor = Exception.class)
    public int deleteOrder(Long userId, Long id) {
        Assert.notNull(userId, "使用者編號（分片鍵）不能為空");
        return demoShardingOrderMapper.delete(new LambdaQueryWrapperX<DemoShardingOrderDO>()
                .eq(DemoShardingOrderDO::getUserId, userId)
                .eq(DemoShardingOrderDO::getId, id));
    }

    public DemoShardingOrderDO getOrder(Long userId, Long id) {
        Assert.notNull(userId, "使用者編號（分片鍵）不能為空");
        return demoShardingOrderMapper.selectOne(DemoShardingOrderDO::getUserId, userId,
                DemoShardingOrderDO::getId, id);
    }

    public List<DemoShardingOrderDO> getOrderListByUserId(Long userId) {
        Assert.notNull(userId, "使用者編號（分片鍵）不能為空");
        return demoShardingOrderMapper.selectListByUserId(userId);
    }

    /**
     * 獲得訂單分頁
     *
     * @param pageParam 分頁引數
     * @param userId    使用者編號，可為空；為空時查詢全部分片，頁碼越大，歸併的資料越多
     * @return 訂單分頁
     */
    public PageResult<DemoShardingOrderDO> getOrderPage(PageParam pageParam, Long userId) {
        return demoShardingOrderMapper.selectPage(pageParam, userId);
    }

}
