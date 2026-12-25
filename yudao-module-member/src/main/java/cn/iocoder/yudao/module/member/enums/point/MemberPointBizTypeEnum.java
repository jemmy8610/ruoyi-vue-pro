package cn.iocoder.yudao.module.member.enums.point;

import cn.hutool.core.util.EnumUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 會員積分的業務型別列舉
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum MemberPointBizTypeEnum implements ArrayValuable<Integer> {

    SIGN(1, "簽到", "簽到獲得 {} 積分", true),
    ADMIN(2, "管理員修改", "管理員修改 {} 積分", true),

    ORDER_USE(11, "訂單積分抵扣", "下單使用 {} 積分", false), // 下單時，扣減積分
    ORDER_USE_CANCEL(12, "訂單積分抵扣（整單取消）", "訂單取消，退還 {} 積分", true), // ORDER_USE 的取消
    ORDER_USE_CANCEL_ITEM(13, "訂單積分抵扣（單個退款）", "訂單退款，退還 {} 積分", true), // ORDER_USE 的取消

    ORDER_GIVE(21, "訂單積分獎勵", "下單獲得 {} 積分", true), // 支付訂單時，贈送積分
    ORDER_GIVE_CANCEL(22, "訂單積分獎勵（整單取消）", "訂單取消，退還 {} 積分", false), // ORDER_GIVE 的取消
    ORDER_GIVE_CANCEL_ITEM(23, "訂單積分獎勵（單個退款）", "訂單退款，扣除贈送的 {} 積分", false) // ORDER_GIVE 的取消
    ;

    /**
     * 型別
     */
    private final Integer type;
    /**
     * 名字
     */
    private final String name;
    /**
     * 描述
     */
    private final String description;
    /**
     * 是否為增加積分；false 表示扣減
     */
    private final boolean add;

    @Override
    public Integer[] array() {
        return new Integer[0];
    }

    public static MemberPointBizTypeEnum getByType(Integer type) {
        return EnumUtil.getBy(MemberPointBizTypeEnum.class,
                e -> Objects.equals(type, e.getType()));
    }

}
