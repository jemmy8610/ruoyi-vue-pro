package cn.iocoder.yudao.module.system.dal.dataobject.permission;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.enums.permission.MenuTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 選單 DO
 *
 * @author ruoyi
 */
@TableName("system_menu")
@KeySequence("system_menu_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class MenuDO extends BaseDO {

    /**
     * 選單編號 - 根節點
     */
    public static final Long ID_ROOT = 0L;

    /**
     * 選單編號
     */
    @TableId
    private Long id;
    /**
     * 選單名稱
     */
    private String name;
    /**
     * 許可權標識
     *
     * 一般格式為：${系統}:${模組}:${操作}
     * 例如說：system:admin:add，即 system 服務的新增管理員。
     *
     * 當我們把該 MenuDO 賦予給角色後，意味著該角色有該資源：
     * - 對於後端，配合 @PreAuthorize 註解，配置 API 介面需要該許可權，從而對 API 介面進行許可權控制。
     * - 對於前端，配合前端標籤，配置按鈕是否展示，避免使用者沒有該許可權時，結果可以看到該操作。
     */
    private String permission;
    /**
     * 選單型別
     *
     * 列舉 {@link MenuTypeEnum}
     */
    private Integer type;
    /**
     * 顯示順序
     */
    private Integer sort;
    /**
     * 父選單ID
     */
    private Long parentId;
    /**
     * 路由地址
     *
     * 如果 path 為 http(s) 時，則它是外鏈
     */
    private String path;
    /**
     * 選單圖示
     */
    private String icon;
    /**
     * 元件路徑
     */
    private String component;
    /**
     * 元件名
     */
    private String componentName;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 是否可見
     *
     * 只有選單、目錄使用
     * 當設定為 true 時，該選單不會展示在側邊欄，但是路由還是存在。例如說，一些獨立的編輯頁面 /edit/1024 等等
     */
    private Boolean visible;
    /**
     * 是否快取
     *
     * 只有選單、目錄使用，否使用 Vue 路由的 keep-alive 特性
     * 注意：如果開啟快取，則必須填寫 {@link #componentName} 屬性，否則無法快取
     */
    private Boolean keepAlive;
    /**
     * 是否總是顯示
     *
     * 如果為 false 時，當該選單隻有一個子選單時，不展示自己，直接展示子選單
     */
    private Boolean alwaysShow;

}
