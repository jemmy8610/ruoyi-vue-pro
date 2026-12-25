package cn.iocoder.yudao.framework.common.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 排序欄位 DTO
 *
 * 類名加了 ing 的原因是，避免和 ES SortField 重名。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SortingField implements Serializable {

    /**
     * 順序 - 升序
     */
    public static final String ORDER_ASC = "asc";
    /**
     * 順序 - 降序
     */
    public static final String ORDER_DESC = "desc";

    /**
     * 欄位
     */
    private String field;
    /**
     * 順序
     */
    private String order;

}
