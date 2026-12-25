package cn.iocoder.yudao.module.infra.service.codegen;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.mybatis.core.util.JdbcUtils;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.CodegenCreateListReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.CodegenUpdateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.CodegenTablePageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.codegen.vo.table.DatabaseTableRespVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.db.DataSourceConfigDO;
import cn.iocoder.yudao.module.infra.dal.mysql.codegen.CodegenColumnMapper;
import cn.iocoder.yudao.module.infra.dal.mysql.codegen.CodegenTableMapper;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenSceneEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import cn.iocoder.yudao.module.infra.framework.codegen.config.CodegenProperties;
import cn.iocoder.yudao.module.infra.service.codegen.inner.CodegenBuilder;
import cn.iocoder.yudao.module.infra.service.codegen.inner.CodegenEngine;
import cn.iocoder.yudao.module.infra.service.db.DataSourceConfigService;
import cn.iocoder.yudao.module.infra.service.db.DatabaseTableService;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.generator.config.po.TableInfo;
import com.google.common.annotations.VisibleForTesting;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.diffList;
import static cn.iocoder.yudao.module.infra.enums.ErrorCodeConstants.*;

/**
 * 程式碼產生 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
public class CodegenServiceImpl implements CodegenService {

    @Resource
    private DatabaseTableService databaseTableService;
    @Resource
    private DataSourceConfigService dataSourceConfigService;

    @Resource
    private CodegenTableMapper codegenTableMapper;
    @Resource
    private CodegenColumnMapper codegenColumnMapper;

    @Resource
    private CodegenBuilder codegenBuilder;
    @Resource
    private CodegenEngine codegenEngine;

    @Resource
    private CodegenProperties codegenProperties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Long> createCodegenList(String author, CodegenCreateListReqVO reqVO) {
        List<Long> ids = new ArrayList<>(reqVO.getTableNames().size());
        // 遍歷新增。雖然效率會低一點，但是沒必要做成完全批次，因為不會這麼大量
        reqVO.getTableNames().forEach(tableName -> ids.add(createCodegen(author, reqVO.getDataSourceConfigId(), tableName)));
        return ids;
    }

    private Long createCodegen(String author, Long dataSourceConfigId, String tableName) {
        // 從資料庫中，獲得資料庫表結構
        TableInfo tableInfo = databaseTableService.getTable(dataSourceConfigId, tableName);
        // 匯入
        return createCodegen0(author, dataSourceConfigId, tableInfo);
    }

    /**
     * 把資料庫表匯入為程式碼產生的表定義和欄位定義
     *
     * 同一資料來源下的同名表只能匯入一次。源表沒有主鍵時，使用第一個欄位作為產生設定的主鍵。
     *
     * @param author             作者
     * @param dataSourceConfigId 資料來源設定編號
     * @param tableInfo          資料庫表結構
     * @return 表定義編號
     */
    private Long createCodegen0(String author, Long dataSourceConfigId, TableInfo tableInfo) {
        // 驗證匯入的表和欄位非空，且都有註解
        validateTableInfo(tableInfo);
        // 驗證是否已經存在
        if (codegenTableMapper.selectByTableNameAndDataSourceConfigId(tableInfo.getName(),
                dataSourceConfigId) != null) {
            throw exception(CODEGEN_TABLE_EXISTS);
        }

        // 構建 CodegenTableDO 物件，插入到 DB 中
        CodegenTableDO table = codegenBuilder.buildTable(tableInfo);
        table.setDataSourceConfigId(dataSourceConfigId);
        table.setScene(CodegenSceneEnum.ADMIN.getScene()); // 預設配置下，使用管理後台的範本
        table.setFrontType(codegenProperties.getFrontType());
        table.setAuthor(author);
        codegenTableMapper.insert(table);

        // 構建 CodegenColumnDO 陣列，插入到 DB 中
        List<CodegenColumnDO> columns = codegenBuilder.buildColumns(table.getId(), tableInfo.getFields());
        // 如果沒有主鍵，則使用第一個欄位作為主鍵
        if (!tableInfo.isHavePrimaryKey()) {
            columns.get(0).setPrimaryKey(true);
        }
        codegenColumnMapper.insertBatch(columns);
        return table.getId();
    }

    /**
     * 驗證資料庫表結構可以用於程式碼產生
     *
     * 表註解和欄位註解會用作生成程式碼的類註解和欄位註解，所以表必須存在且有註解，每個欄位也必須有註解。
     * 匯入和同步都會呼叫。
     *
     * @param tableInfo 資料庫表結構
     */
    @VisibleForTesting
    void validateTableInfo(TableInfo tableInfo) {
        if (tableInfo == null) {
            throw exception(CODEGEN_IMPORT_TABLE_NULL);
        }
        if (StrUtil.isEmpty(tableInfo.getComment())) {
            throw exception(CODEGEN_TABLE_INFO_TABLE_COMMENT_IS_NULL);
        }
        if (CollUtil.isEmpty(tableInfo.getFields())) {
            throw exception(CODEGEN_IMPORT_COLUMNS_NULL);
        }
        tableInfo.getFields().forEach(field -> {
            if (StrUtil.isEmpty(field.getComment())) {
                throw exception(CODEGEN_TABLE_INFO_COLUMN_COMMENT_IS_NULL, field.getName());
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCodegen(CodegenUpdateReqVO updateReqVO) {
        // 驗證是否已經存在
        if (codegenTableMapper.selectById(updateReqVO.getTable().getId()) == null) {
            throw exception(CODEGEN_TABLE_NOT_EXISTS);
        }
        // 驗證主表欄位存在
        if (ObjUtil.equals(updateReqVO.getTable().getTemplateType(), CodegenTemplateTypeEnum.SUB.getType())) {
            if (codegenTableMapper.selectById(updateReqVO.getTable().getMasterTableId()) == null) {
                throw exception(CODEGEN_MASTER_TABLE_NOT_EXISTS, updateReqVO.getTable().getMasterTableId());
            }
            if (CollUtil.findOne(updateReqVO.getColumns(),  // 關聯主表的欄位不存在
                    column -> column.getId().equals(updateReqVO.getTable().getSubJoinColumnId())) == null) {
                throw exception(CODEGEN_SUB_COLUMN_NOT_EXISTS, updateReqVO.getTable().getSubJoinColumnId());
            }
        }
        // 驗證樹表欄位存在（以該表在資料庫中的真實欄位為準，避免引用其它表的欄位）
        if (CodegenTemplateTypeEnum.isTree(updateReqVO.getTable().getTemplateType())) {
            List<CodegenColumnDO> dbColumns = codegenColumnMapper.selectListByTableId(updateReqVO.getTable().getId());
            Set<Long> columnIds = convertSet(dbColumns, CodegenColumnDO::getId);
            validateTreeColumnExists(columnIds, updateReqVO.getTable().getTreeParentColumnId());
            validateTreeColumnExists(columnIds, updateReqVO.getTable().getTreeNameColumnId());
        }

        // 更新 table 表定義
        CodegenTableDO updateTableObj = BeanUtils.toBean(updateReqVO.getTable(), CodegenTableDO.class);
        codegenTableMapper.updateById(updateTableObj);
        // 更新 column 欄位定義
        List<CodegenColumnDO> updateColumnObjs = BeanUtils.toBean(updateReqVO.getColumns(), CodegenColumnDO.class);
        updateColumnObjs.forEach(updateColumnObj -> codegenColumnMapper.updateById(updateColumnObj));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncCodegenFromDB(Long tableId) {
        // 驗證是否已經存在
        CodegenTableDO table = codegenTableMapper.selectById(tableId);
        if (table == null) {
            throw exception(CODEGEN_TABLE_NOT_EXISTS);
        }
        // 從資料庫中，獲得資料庫表結構
        TableInfo tableInfo = databaseTableService.getTable(table.getDataSourceConfigId(), table.getTableName());
        // 執行同步
        syncCodegen0(table, tableInfo);
    }

    /**
     * 把資料庫表結構同步到已匯入的欄位定義
     *
     * 按列名對比。新列新增，已刪除的列刪除，同名列只更新資料庫結構屬性，保留編號和使用者配置。
     * 刪除的列仍被樹表或子表配置引用時，拒絕同步。全部無變化時提示無需同步。
     *
     * @param table     表定義
     * @param tableInfo 資料庫表結構
     */
    private void syncCodegen0(CodegenTableDO table, TableInfo tableInfo) {
        // 1. 驗證匯入的表和欄位非空，且都有註解
        validateTableInfo(tableInfo);

        // 2. 按資料庫的全部欄位構建 CodegenColumnDO 陣列，ordinalPosition 與匯入時一致，從 1 開始
        List<CodegenColumnDO> newColumns = codegenBuilder.buildColumns(table.getId(), tableInfo.getFields());
        if (!tableInfo.isHavePrimaryKey()) { // 與匯入時一致：沒有主鍵時，使用第一個欄位作為主鍵
            newColumns.get(0).setPrimaryKey(true);
        }
        List<CodegenColumnDO> codegenColumns = codegenColumnMapper.selectListByTableId(table.getId());
        Map<String, CodegenColumnDO> codegenColumnMap = convertMap(codegenColumns, CodegenColumnDO::getColumnName);

        // 3.1 按 columnName 分出【新增】【同名】【刪除】的欄位
        List<List<CodegenColumnDO>> diffList = diffList(codegenColumns, newColumns,
                (oldVal, newVal) -> ObjUtil.equals(oldVal.getColumnName(), newVal.getColumnName()));
        List<CodegenColumnDO> insertColumns = diffList.get(0);
        List<CodegenColumnDO> deleteColumns = diffList.get(2);
        // 3.2 同名欄位：只更新結構有變化的，沿用舊編號，僅寫入資料庫結構相關的屬性，保留使用者配置
        List<CodegenColumnDO> updateColumns = new ArrayList<>();
        for (CodegenColumnDO newColumn : diffList.get(1)) {
            CodegenColumnDO codegenColumn = codegenColumnMap.get(newColumn.getColumnName());
            if (isColumnStructureEquals(codegenColumn, newColumn)) {
                continue;
            }
            // 注意：javaType 可在介面人工修改，且庫中未記錄匯入時的預設值，無法區分預設值與使用者配置，因此同步時不覆蓋
            updateColumns.add(new CodegenColumnDO().setId(codegenColumn.getId())
                    .setDataType(newColumn.getDataType())
                    .setColumnComment(newColumn.getColumnComment())
                    .setNullable(newColumn.getNullable())
                    .setPrimaryKey(newColumn.getPrimaryKey())
                    .setOrdinalPosition(newColumn.getOrdinalPosition()));
        }
        if (CollUtil.isEmpty(insertColumns) && CollUtil.isEmpty(updateColumns) && CollUtil.isEmpty(deleteColumns)) {
            throw exception(CODEGEN_SYNC_NONE_CHANGE);
        }
        // 3.3 驗證刪除的欄位，沒有被樹表、子表的關聯配置引用，避免引用懸空
        validateSyncDeleteColumnsNotReferenced(table, deleteColumns);

        // 4. 執行同步
        if (CollUtil.isNotEmpty(insertColumns)) {
            codegenColumnMapper.insertBatch(insertColumns);
        }
        if (CollUtil.isNotEmpty(updateColumns)) {
            codegenColumnMapper.updateBatch(updateColumns);
        }
        if (CollUtil.isNotEmpty(deleteColumns)) {
            codegenColumnMapper.deleteByIds(convertSet(deleteColumns, CodegenColumnDO::getId));
        }
    }

    /**
     * 判斷同名欄位的資料庫結構是否一致
     *
     * 只比較欄位型別、註解、可空、主鍵和序號這些資料庫結構屬性。
     * 使用者在介面配置的 javaType、javaField、字典等不參與比較，同步時也不覆蓋。
     *
     * @param column    已儲存的欄位
     * @param newColumn 按資料庫目前結構構建的欄位
     * @return 是否一致
     */
    private static boolean isColumnStructureEquals(CodegenColumnDO column, CodegenColumnDO newColumn) {
        return ObjUtil.equals(column.getDataType(), newColumn.getDataType())
                && ObjUtil.equals(column.getColumnComment(), newColumn.getColumnComment())
                && ObjUtil.equals(column.getNullable(), newColumn.getNullable())
                && ObjUtil.equals(column.getPrimaryKey(), newColumn.getPrimaryKey())
                && ObjUtil.equals(column.getOrdinalPosition(), newColumn.getOrdinalPosition());
    }

    /**
     * 驗證同步要刪除的欄位，沒有被表的產生設定引用
     *
     * 目前檢查樹表的父編號欄位、名稱欄位，以及子表關聯主表的欄位。
     * 這些配置儲存的是欄位編號。欄位被刪後配置會指向不存在的欄位，生成程式碼時出錯，所以在寫庫前拒絕同步。
     *
     * @param table         表定義
     * @param deleteColumns 資料庫中已不存在、準備刪除的欄位
     */
    private static void validateSyncDeleteColumnsNotReferenced(CodegenTableDO table, List<CodegenColumnDO> deleteColumns) {
        // 1. 收集表配置引用的欄位編號
        Set<Long> referencedColumnIds = new HashSet<>();
        if (CodegenTemplateTypeEnum.isTree(table.getTemplateType())) {
            referencedColumnIds.add(table.getTreeParentColumnId());
            referencedColumnIds.add(table.getTreeNameColumnId());
        }
        if (ObjUtil.equals(table.getTemplateType(), CodegenTemplateTypeEnum.SUB.getType())) {
            referencedColumnIds.add(table.getSubJoinColumnId());
        }
        // 2. 待刪除的欄位中有被引用的，則拒絕同步
        CodegenColumnDO referencedColumn = CollUtil.findOne(deleteColumns,
                column -> referencedColumnIds.contains(column.getId()));
        if (referencedColumn != null) {
            throw exception(CODEGEN_SYNC_DELETE_COLUMN_REFERENCED, referencedColumn.getColumnName());
        }
    }

    /**
     * 驗證樹表配置的欄位，屬於本表
     *
     * columnIds 由呼叫方按表編號從資料庫查詢得到，不使用請求裡提交的欄位。
     * 這樣能攔住不存在或屬於其它表的欄位編號。
     *
     * @param columnIds 本表已儲存的欄位編號
     * @param columnId  樹表配置的欄位編號
     */
    private static void validateTreeColumnExists(Set<Long> columnIds, Long columnId) {
        if (!columnIds.contains(columnId)) {
            throw exception(CODEGEN_TREE_COLUMN_NOT_EXISTS, columnId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCodegen(Long tableId) {
        // 驗證是否已經存在
        if (codegenTableMapper.selectById(tableId) == null) {
            throw exception(CODEGEN_TABLE_NOT_EXISTS);
        }

        // 刪除 table 表定義
        codegenTableMapper.deleteById(tableId);
        // 刪除 column 欄位定義
        codegenColumnMapper.deleteListByTableId(tableId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCodegenList(List<Long> tableIds) {
        if (CollUtil.isEmpty(tableIds)) {
            return;
        }
        // 批次刪除 table 表定義
        codegenTableMapper.deleteByIds(tableIds);
        // 批次刪除 column 欄位定義
        codegenColumnMapper.deleteListByTableId(tableIds);
    }

    @Override
    public List<CodegenTableDO> getCodegenTableList(Long dataSourceConfigId) {
        return codegenTableMapper.selectListByDataSourceConfigId(dataSourceConfigId);
    }

    @Override
    public PageResult<CodegenTableDO> getCodegenTablePage(CodegenTablePageReqVO pageReqVO) {
        return codegenTableMapper.selectPage(pageReqVO);
    }

    @Override
    public CodegenTableDO getCodegenTable(Long id) {
        return codegenTableMapper.selectById(id);
    }

    @Override
    public List<CodegenColumnDO> getCodegenColumnListByTableId(Long tableId) {
        return codegenColumnMapper.selectListByTableId(tableId);
    }

    @Override
    public Map<String, String> generateCodes(Long tableId) {
        // 驗證是否已經存在
        CodegenTableDO table = codegenTableMapper.selectById(tableId);
        if (table == null) {
            throw exception(CODEGEN_TABLE_NOT_EXISTS);
        }
        List<CodegenColumnDO> columns = codegenColumnMapper.selectListByTableId(tableId);
        if (CollUtil.isEmpty(columns)) {
            throw exception(CODEGEN_COLUMN_NOT_EXISTS);
        }
        // 如果是樹表，則驗證父編號、名稱欄位存在
        if (CodegenTemplateTypeEnum.isTree(table.getTemplateType())) {
            Set<Long> columnIds = convertSet(columns, CodegenColumnDO::getId);
            validateTreeColumnExists(columnIds, table.getTreeParentColumnId());
            validateTreeColumnExists(columnIds, table.getTreeNameColumnId());
        }

        // 如果是主子表，則載入對應的子表資訊
        List<CodegenTableDO> subTables = null;
        List<List<CodegenColumnDO>> subColumnsList = null;
        if (CodegenTemplateTypeEnum.isMaster(table.getTemplateType())) {
            // 驗證子表存在
            subTables = codegenTableMapper.selectListByTemplateTypeAndMasterTableId(
                    CodegenTemplateTypeEnum.SUB.getType(), tableId);
            if (CollUtil.isEmpty(subTables)) {
                throw exception(CODEGEN_MASTER_GENERATION_FAIL_NO_SUB_TABLE);
            }
            // 驗證子表的關聯欄位存在
            subColumnsList = new ArrayList<>();
            for (CodegenTableDO subTable : subTables) {
                List<CodegenColumnDO> subColumns = codegenColumnMapper.selectListByTableId(subTable.getId());
                if (CollUtil.findOne(subColumns, column -> column.getId().equals(subTable.getSubJoinColumnId())) == null) {
                    throw exception(CODEGEN_SUB_COLUMN_NOT_EXISTS, subTable.getId());
                }
                subColumnsList.add(subColumns);
            }
        }

        // 取得資料來源對應的資料庫型別
        DataSourceConfigDO dataSourceConfig = dataSourceConfigService.getDataSourceConfig(table.getDataSourceConfigId());
        DbType dbType = JdbcUtils.getDbType(dataSourceConfig.getUrl());
        // 執行生成
        return codegenEngine.execute(dbType, table, columns, subTables, subColumnsList);
    }

    @Override
    public List<DatabaseTableRespVO> getDatabaseTableList(Long dataSourceConfigId, String name, String comment) {
        List<TableInfo> tables = databaseTableService.getTableList(dataSourceConfigId, name, comment);
        // 移除在 Codegen 中，已經存在的
        Set<String> existsTables = convertSet(
                codegenTableMapper.selectListByDataSourceConfigId(dataSourceConfigId), CodegenTableDO::getTableName);
        tables.removeIf(table -> existsTables.contains(table.getName()));
        return BeanUtils.toBean(tables, DatabaseTableRespVO.class);
    }

}
