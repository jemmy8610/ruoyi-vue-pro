package cn.iocoder.yudao.module.infra.seatademo;

import com.baomidou.dynamic.datasource.annotation.DS;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/**
 * 分散式事務示例帳戶 Service
 *
 * 作為全域性事務中的一個分支：在 seata_account 資料來源上執行本地事務，提交時由 Seata 註冊分支、寫入 undo_log
 *
 * @author 芋道原始碼
 */
@Service
@DS(DemoSeataAccountMapper.DATA_SOURCE) // 先切換到 seata_account 資料來源，再開啟 @Transactional 事務
@RequiredArgsConstructor // 使用構造方法注入，避免 JDK 8 與 JDK 17+ 分支的 @Resource 包名不同
public class DemoSeataAccountService {

    private final DemoSeataAccountMapper demoSeataAccountMapper;

    @Transactional(rollbackFor = Exception.class)
    public void deductBalance(Long userId, Integer amount) {
        Assert.notNull(userId, "使用者編號不能為空");
        Assert.isTrue(amount != null && amount > 0, "扣減金額必須大於 0");
        int updateCount = demoSeataAccountMapper.updateBalanceDecr(userId, amount);
        if (updateCount == 0) {
            // 丟擲異常，不要吞掉：本地事務回滾，並由全域性事務的發起方回滾其它分支
            throw invalidParamException("使用者({}) 的帳戶不存在或餘額不足", userId);
        }
    }

    public DemoSeataAccountDO getAccount(Long userId) {
        return demoSeataAccountMapper.selectByUserId(userId);
    }

}
