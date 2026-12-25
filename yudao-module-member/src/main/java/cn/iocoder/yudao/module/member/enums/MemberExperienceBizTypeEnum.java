package cn.iocoder.yudao.module.member.enums;

import cn.hutool.core.util.EnumUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 會員經驗 - 業務型別
 *
 * @author owen
 */
@Getter
@AllArgsConstructor
public enum MemberExperienceBizTypeEnum {

    /**
     * 管理員調整、邀請新使用者、下單、退單、簽到、抽獎
     */
    ADMIN(0, "管理員調整", "管理員調整獲得 {} 經驗", true),
    INVITE_REGISTER(1, "邀新獎勵", "邀請好友獲得 {} 經驗", true),
    SIGN_IN(4, "簽到獎勵", "簽到獲得 {} 經驗", true),
    LOTTERY(5, "抽獎獎勵", "抽獎獲得 {} 經驗", true),
    ORDER_GIVE(11, "下單獎勵", "下單獲得 {} 經驗", true),
    ORDER_GIVE_CANCEL(12, "下單獎勵（整單取消）", "取消訂單獲得 {} 經驗", false), // ORDER_GIVE 的取消
    ORDER_GIVE_CANCEL_ITEM(13, "下單獎勵（單個退款）", "退款訂單獲得 {} 經驗", false), // ORDER_GIVE 的取消
    ;

    /**
     * 業務型別
     */
    private final int type;
    /**
     * 標題
     */
    private final String title;
    /**
     * 描述
     */
    private final String description;
    /**
     * 是否為增加經驗
     *
     * false 表示扣減：增加會員經驗時，傳入的正數會被轉成負數
     */
    private final boolean add;

    public static MemberExperienceBizTypeEnum getByType(Integer type) {
        return EnumUtil.getBy(MemberExperienceBizTypeEnum.class,
                e -> Objects.equals(type, e.getType()));
    }
}
