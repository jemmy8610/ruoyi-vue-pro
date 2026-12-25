package cn.iocoder.yudao.module.infra.service.db;

import com.baomidou.mybatisplus.generator.config.po.TableInfo;

import java.util.List;

/**
 * 資料庫表 Service
 *
 * @author 芋道原始碼
 */
public interface DatabaseTableService {

    /**
     * 獲得表列表，基於表名稱 + 表描述進行模糊匹配
     *
     * @param dataSourceConfigId 資料來源設定的編號
     * @param nameLike           表名稱，模糊匹配
     * @param commentLike        表描述，模糊匹配
     * @return 表列表
     */
    List<TableInfo> getTableList(Long dataSourceConfigId, String nameLike, String commentLike);

    /**
     * 獲得指定表名
     *
     * @param dataSourceConfigId 資料來源設定的編號
     * @param tableName          表名稱
     * @return 表
     */
    TableInfo getTable(Long dataSourceConfigId, String tableName);

}
