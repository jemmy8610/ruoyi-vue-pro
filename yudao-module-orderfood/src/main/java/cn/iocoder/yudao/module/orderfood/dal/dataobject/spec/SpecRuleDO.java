package cn.iocoder.yudao.module.orderfood.dal.dataobject.spec;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 商品規格範本 DO
 */
@TableName("orderfood_spec_rule")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpecRuleDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 規格名稱
     */
    private String ruleName;
    /**
     * 規格值（JSON 陣列，格式 [{"value":"甜度","detail":["全糖","微糖"]}]）
     */
    private String ruleValue;

}
