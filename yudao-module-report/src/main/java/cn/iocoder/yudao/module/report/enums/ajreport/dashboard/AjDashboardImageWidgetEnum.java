package cn.iocoder.yudao.module.report.enums.ajreport.dashboard;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * AJ 大屏裡帶圖片的元件型別：匯出時打包其中的圖片，匯入時重新上傳並替換地址
 *
 * 型別、圖片鍵名都是前端設計器儲存在元件 setup 裡的值，不能改；imageAdress 是 AJ-Report 前端的拼寫
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDashboardImageWidgetEnum {

    /**
     * 圖片元件
     */
    IMAGE("widget-image", Arrays.asList("imageAdress")),
    /**
     * 輪播圖片元件：源裡未啟用，遷入時補齊為 image1 ~ image6 六個圖片槽位
     */
    SLIDER("widget-slider", Arrays.asList("image1", "image2", "image3", "image4", "image5", "image6"));

    /**
     * 元件型別
     */
    private final String type;
    /**
     * setup 裡存圖片地址的鍵
     */
    private final List<String> imageKeys;

    public static AjDashboardImageWidgetEnum of(String type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

}
