package cn.iocoder.yudao.module.system.seatademo;

import cn.iocoder.yudao.module.infra.seatademo.DemoSeataAccountService;
import lombok.RequiredArgsConstructor;
import org.apache.seata.spring.annotation.GlobalTransactional;
import org.springframework.stereotype.Service;

/**
 * 分散式事務示例下單 Service，即全域性事務的入口（發起方）
 *
 * 單體專案中，訂單、帳戶是同一個程序的兩個資料來源（seata_order、seata_account），直接呼叫帳戶 Service
 *
 * @author 芋道原始碼
 */
@Service // 使用 @Service 元件掃描註冊：Seata 2.6 不會增強 @Bean 方法定義的 Bean，@GlobalTransactional 會失效
@RequiredArgsConstructor // 使用構造方法注入，避免 JDK 8 與 JDK 17+ 分支的 @Resource 包名不同
public class DemoSeataTradeService {

    private final DemoSeataOrderService demoSeataOrderService;
    private final DemoSeataAccountService demoSeataAccountService;

    /**
     * 下單：建立訂單 + 扣減餘額，兩個資料來源的操作要麼都成功，要麼都回滾
     *
     * 注意，這裡只新增 @GlobalTransactional，【不要】新增 @Transactional：
     * 本地事務會在開始時固定一個資料來源的連線，導致後續的 @DS 切換失效，兩個分支的事務由各自的 Service 開啟
     *
     * @param orderId 訂單編號，由呼叫方生成，作為冪等主鍵
     * @param userId  使用者編號
     * @param amount  訂單金額，單位：分
     */
    @GlobalTransactional(name = "demo-seata-place-order", rollbackFor = Exception.class)
    public void placeOrder(Long orderId, Long userId, Integer amount) {
        // 1. 建立訂單：分支一，本地事務提交後，訂單已經寫入 seata_order 庫，同時記錄 undo_log
        demoSeataOrderService.createOrder(orderId, userId, amount);
        // 2. 扣減餘額：分支二；餘額不足時丟擲異常，Seata 根據 undo_log 刪除分支一已經提交的訂單
        demoSeataAccountService.deductBalance(userId, amount);
    }

}
