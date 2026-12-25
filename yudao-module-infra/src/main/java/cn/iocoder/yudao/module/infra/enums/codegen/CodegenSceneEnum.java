package cn.iocoder.yudao.module.infra.enums.codegen;

import lombok.AllArgsConstructor;
import lombok.Getter;

import static cn.hutool.core.util.ArrayUtil.*;

/**
 * 程式碼產生的場景列舉
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Getter
public enum CodegenSceneEnum {

    ADMIN(1, "管理後台", "admin", ""),
    APP(2, "使用者 APP", "app", "App");

    /**
     * 場景
     */
    private final Integer scene;
    /**
     * 場景名
     */
    private final String name;
    /**
     * 基礎包名
     */
    private final String basePackage;
    /**
     * Controller 和 VO 類的字首
     */
    private final String prefixClass;

    public static CodegenSceneEnum valueOf(Integer scene) {
        return firstMatch(sceneEnum -> sceneEnum.getScene().equals(scene), values());
    }

}
