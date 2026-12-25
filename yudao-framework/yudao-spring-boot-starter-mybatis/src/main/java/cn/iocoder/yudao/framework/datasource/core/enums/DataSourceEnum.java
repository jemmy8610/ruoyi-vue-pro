package cn.iocoder.yudao.framework.datasource.core.enums;

/**
 * 對應於多資料來源中不同資料來源設定
 *
 * 透過在方法上，使用 {@link com.baomidou.dynamic.datasource.annotation.DS} 註解，設定使用的資料來源。
 * 注意，預設是 {@link #MASTER} 資料來源
 */
public interface DataSourceEnum {

    /**
     * 主庫，推薦使用 {@link com.baomidou.dynamic.datasource.annotation.Master} 註解
     */
    String MASTER = "master";
    /**
     * 從庫，推薦使用 {@link com.baomidou.dynamic.datasource.annotation.Slave} 註解
     */
    String SLAVE = "slave";

}
