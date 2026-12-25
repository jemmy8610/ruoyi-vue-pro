package cn.iocoder.yudao.module.system.seatademo;

import com.baomidou.dynamic.datasource.annotation.DS;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

/**
 * 分散式事務示例訂單 Service
 *
 * 作為全域性事務中的一個分支：在 seata_order 資料來源上執行本地事務，提交時由 Seata 註冊分支、寫入 undo_log
 *
 * @author 芋道原始碼
 */
@Service
@DS(DemoSeataOrderMapper.DATA_SOURCE) // 先切換到 seata_order 資料來源，再開啟 @Transactional 事務
@RequiredArgsConstructor // 使用構造方法注入，避免 JDK 8 與 JDK 17+ 分支的 @Resource 包名不同
public class DemoSeataOrderService {

    private final DemoSeataOrderMapper demoSeataOrderMapper;

    @Transactional(rollbackFor = Exception.class)
    public void createOrder(Long id, Long userId, Integer amount) {
        Assert.notNull(id, "訂單編號不能為空");
        Assert.notNull(userId, "使用者編號不能為空");
        Assert.isTrue(amount != null && amount > 0, "訂單金額必須大於 0");
        DemoSeataOrderDO order = DemoSeataOrderDO.builder().id(id).userId(userId).amount(amount).build();
        demoSeataOrderMapper.insert(order); // 主鍵衝突時丟擲 DuplicateKeyException，所在的全域性事務回滾
    }

    public DemoSeataOrderDO getOrder(Long id) {
        return demoSeataOrderMapper.selectById(id);
    }

}
