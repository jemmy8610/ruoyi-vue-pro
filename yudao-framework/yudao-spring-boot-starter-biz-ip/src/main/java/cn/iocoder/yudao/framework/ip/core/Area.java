package cn.iocoder.yudao.framework.ip.core;

import cn.iocoder.yudao.framework.ip.core.enums.AreaTypeEnum;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.List;

/**
 * 區域節點，包括國家、省份、城市、地區等資訊
 *
 * 資料可見 resources/area.csv 檔案
 *
 * @author 芋道原始碼
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString(exclude = {"parent"}) // 參見 https://gitee.com/yudaocode/yudao-cloud-mini/pulls/2 原因
public class Area {

    /**
     * 編號 - 全球，即根目錄
     */
    public static final Integer ID_GLOBAL = 0;
    /**
     * 編號 - 中國
     */
    public static final Integer ID_CHINA = 1;

    /**
     * 編號
     */
    private Integer id;
    /**
     * 名字
     */
    private String name;
    /**
     * 型別
     *
     * 列舉 {@link AreaTypeEnum}
     */
    private Integer type;

    /**
     * 父節點
     */
    @JsonManagedReference
    private Area parent;
    /**
     * 子節點
     */
    @JsonBackReference
    private List<Area> children;

}
