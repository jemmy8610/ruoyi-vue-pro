package cn.iocoder.yudao.framework.common.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "可排序的分頁引數")
@Data
public class SortablePageParam extends PageParam {

    @Schema(description = "排序欄位")
    private List<SortingField> sortingFields;

}