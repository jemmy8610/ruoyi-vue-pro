package cn.iocoder.yudao.framework.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件地址
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum DocumentEnum {

    REDIS_INSTALL("https://gitee.com/zhijiantianya/ruoyi-vue-pro/issues/I4VCSJ", "Redis 安裝文件"),
    TENANT("https://doc.iocoder.cn", "SaaS 多租戶文件");

    private final String url;
    private final String memo;

}
