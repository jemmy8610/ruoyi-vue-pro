package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileMapper;
import cn.iocoder.yudao.module.infra.service.file.FileService;
import lombok.extern.slf4j.Slf4j;

// TODO @AI：挪到 core/util 包？DONE：已從 core/dashboard 挪到 core/util，Excel 匯出（AjExcelServiceImpl）也讀圖片，不只屬於大屏
/**
 * 大屏匯出時讀取圖片內容的工具類
 *
 * 只讀取「屬於宿主檔案服務」的地址：地址（去掉查詢串後）必須與檔案服務已記錄的某個檔案的訪問地址完全一致，內容直接經檔案服務
 * 讀取，不發起任何出站 HTTP 請求，因此大屏配置裡寫成任意內網/外網地址都不會被當成下載目標。
 * 不用 HttpUtil 按地址下載：那樣匯出能讀的範圍會從檔案服務登記過的檔案擴大到服務端能訪問的任意地址
 *
 * @author 芋道原始碼
 */
@Slf4j
public final class AjDashboardImageUtils {

    /**
     * 圖片地址的最大長度
     */
    private static final int MAX_URL_LENGTH = 1024;

    /**
     * 讀取宿主檔案服務裡的圖片
     *
     * @param url      大屏配置裡引用的圖片地址
     * @param maxBytes 檔案大小上限
     * @return 檔案內容；地址不屬於宿主檔案服務、檔案不存在、超過大小上限或讀取失敗時返回 null，呼叫方保留原地址
     */
    public static byte[] read(String url, long maxBytes) {
        // 1. 按訪問地址查檔案服務的記錄，同一地址有多條時取最新的
        String normalized = normalize(url);
        if (normalized == null) {
            return null;
        }
        FileDO file = CollUtil.getLast(SpringUtil.getBean(FileMapper.class).selectList(FileDO::getUrl, normalized));
        if (file == null || (file.getSize() != null && file.getSize() > maxBytes)) {
            return null;
        }

        // 2. 經檔案服務讀取內容
        try {
            byte[] content = SpringUtil.getBean(FileService.class).getFileContent(file.getConfigId(), file.getPath());
            return content == null || content.length > maxBytes ? null : content;
        } catch (Exception ex) {
            log.warn("[read][讀取檔案服務的圖片失敗，保留原地址] url={}", normalized, ex);
            return null;
        }
    }

    /**
     * 去掉首尾空白和查詢串、錨點；空白或過長的地址返回 null
     */
    private static String normalize(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        String result = HttpUtils.removeUrlPathQueryAndFragment(url.trim());
        return result.isEmpty() || result.length() > MAX_URL_LENGTH ? null : result;
    }

}
