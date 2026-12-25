package cn.iocoder.yudao.framework.translate.core;

import cn.hutool.core.collection.CollUtil;
import org.dromara.core.trans.vo.VO;
import org.dromara.trans.service.impl.TransService;

import java.util.List;

/**
 * VO 資料翻譯 Utils
 *
 * @author 芋道原始碼
 */
public class TranslateUtils {

    private static TransService transService;

    public static void init(TransService transService) {
        TranslateUtils.transService = transService;
    }

    /**
     * 資料翻譯
     *
     * 使用場景：無法使用 @TransMethodResult 註解的場景，只能透過手動觸發翻譯
     *
     * @param data 資料
     * @return 翻譯結果
     */
    public static <T extends VO> List<T> translate(List<T> data) {
        if (CollUtil.isNotEmpty((data))) {
            transService.transBatch(data);
        }
        return data;
    }

}
