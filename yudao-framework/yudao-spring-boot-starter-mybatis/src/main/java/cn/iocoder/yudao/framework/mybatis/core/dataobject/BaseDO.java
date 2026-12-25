package cn.iocoder.yudao.framework.mybatis.core.dataobject;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.dromara.core.trans.vo.TransPojo;
import lombok.Data;
import org.apache.ibatis.type.JdbcType;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 基礎實體物件
 *
 * 為什麼實現 {@link TransPojo} 介面？
 * 因為使用 Easy-Trans TransType.SIMPLE 模式，整合 MyBatis Plus 查詢
 *
 * @author 芋道原始碼
 */
@Data
@JsonIgnoreProperties(value = "transMap") // 由於 Easy-Trans 會新增 transMap 屬性，避免 Jackson 在 Spring Cache 反序列化報錯
public abstract class BaseDO implements Serializable, TransPojo {

    /**
     * 建立時間
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /**
     * 最後更新時間
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    /**
     * 建立者，目前使用 SysUser 的 id 編號
     *
     * 使用 String 型別的原因是，未來可能會存在非數值的情況，留好拓展性。
     */
    @TableField(fill = FieldFill.INSERT, jdbcType = JdbcType.VARCHAR)
    private String creator;
    /**
     * 更新者，目前使用 SysUser 的 id 編號
     *
     * 使用 String 型別的原因是，未來可能會存在非數值的情況，留好拓展性。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE, jdbcType = JdbcType.VARCHAR)
    private String updater;
    /**
     * 是否刪除
     */
    @TableLogic
    private Boolean deleted;

    /**
     * 把 creator、createTime、updateTime、updater 都清空，避免前端直接傳遞 creator 之類的欄位，直接就被更新了
     */
    public void clean(){
        this.creator = null;
        this.createTime = null;
        this.updater = null;
        this.updateTime = null;
    }

}
