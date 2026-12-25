package cn.iocoder.yudao.module.infra.enums.codegen;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 程式碼產生的 VO 型別列舉
 *
 * 目前的作用：Controller 新增、修改、響應時，使用 VO 還是 DO
 * 注意：不包括 Controller 的分頁引數！
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum CodegenVOTypeEnum {

    VO(10, "VO"),
    DO(20, "DO");

    /**
     * 場景
     */
    private final Integer type;
    /**
     * 場景名
     */
    private final String name;

}
