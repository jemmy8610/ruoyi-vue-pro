package cn.iocoder.yudao.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 專案的啟動類
 *
 * 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
 * 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
 * 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
 *
 * @author 芋道原始碼
 */
@SuppressWarnings("SpringComponentScan") // 忽略 IDEA 無法識別 ${yudao.info.base-package}
@SpringBootApplication(scanBasePackages = {"${yudao.info.base-package}.server", "${yudao.info.base-package}.module"})
public class YudaoServerApplication {

    public static void main(String[] args) {
        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章

        SpringApplication.run(YudaoServerApplication.class, args);
//        new SpringApplicationBuilder(YudaoServerApplication.class)
//                .applicationStartup(new BufferingApplicationStartup(20480))
//                .run(args);

        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
        // 如果你碰到啟動的問題，請認真閱讀 https://doc.iocoder.cn/quick-start/ 文章
    }

}
