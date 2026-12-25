package cn.iocoder.yudao.module.infra.dal.dataobject.codegen;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.dal.dataobject.db.DataSourceConfigDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenFrontTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenSceneEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.generator.config.po.TableInfo;
import lombok.Data;

/**
 * 程式碼產生 table 表定義
 *
 * @author 芋道原始碼
 */
@TableName(value = "infra_codegen_table", autoResultMap = true)
@KeySequence("infra_codegen_table_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class CodegenTableDO extends BaseDO {

    /**
     * ID 編號
     */
    @TableId
    private Long id;

    /**
     * 資料來源編號
     *
     * 關聯 {@link DataSourceConfigDO#getId()}
     */
    private Long dataSourceConfigId;
    /**
     * 生成場景
     *
     * 列舉 {@link CodegenSceneEnum}
     */
    private Integer scene;

    // ========== 表相關欄位 ==========

    /**
     * 表名稱
     *
     * 關聯 {@link TableInfo#getName()}
     */
    private String tableName;
    /**
     * 表描述
     *
     * 關聯 {@link TableInfo#getComment()}
     */
    private String tableComment;
    /**
     * 備註
     */
    private String remark;

    // ========== 類相關欄位 ==========

    /**
     * 模組名，即一級目錄
     *
     * 例如說，system、infra、tool 等等
     */
    private String moduleName;
    /**
     * 業務名，即二級目錄
     *
     * 例如說，user、permission、dict 等等
     */
    private String businessName;
    /**
     * 類名稱（首字母大寫）
     *
     * 例如說，SysUser、SysMenu、SysDictData 等等
     */
    private String className;
    /**
     * 類描述
     */
    private String classComment;
    /**
     * 作者
     */
    private String author;

    // ========== 生成相關欄位 ==========

    /**
     * 範本型別
     *
     * 列舉 {@link CodegenTemplateTypeEnum}
     */
    private Integer templateType;
    /**
     * 程式碼產生的前端型別
     *
     * 列舉 {@link CodegenFrontTypeEnum}
     */
    private Integer frontType;

    // ========== 選單相關欄位 ==========

    /**
     * 父選單編號
     *
     * 關聯 MenuDO 的 id 屬性
     */
    private Long parentMenuId;

    // ========== 主子表相關欄位 ==========

    /**
     * 主表的編號
     *
     * 關聯 {@link CodegenTableDO#getId()}
     */
    private Long masterTableId;
    /**
     * 【自己】子表關聯主表的欄位編號
     *
     * 關聯 {@link CodegenColumnDO#getId()}
     */
    private Long subJoinColumnId;
    /**
     * 主表與子表是否一對多
     *
     * true：一對多
     * false：一對一
     */
    private Boolean subJoinMany;

    // ========== 樹表相關欄位 ==========

    /**
     * 樹表的父欄位編號
     *
     * 關聯 {@link CodegenColumnDO#getId()}
     */
    private Long treeParentColumnId;
    /**
     * 樹表的名字欄位編號
     *
     * 名字的用途：新增或修改時，select 框展示的欄位
     *
     * 關聯 {@link CodegenColumnDO#getId()}
     */
    private Long treeNameColumnId;

}
