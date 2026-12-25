package cn.iocoder.yudao.framework.common.util.spring;

import cn.hutool.extra.spring.SpringUtil;

/**
 * Spring 工具類
 *
 * @author 芋道原始碼
 */
public class SpringUtils extends SpringUtil {

    /**
     * 是否為生產環境
     *
     * @return 是否生產環境
     */
    public static boolean isProd() {
        String activeProfile = getActiveProfile();
        return "prod".equals(activeProfile);
    }

}
