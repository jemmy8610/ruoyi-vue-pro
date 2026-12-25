package cn.iocoder.yudao.module.report.dal.mysql.ajreport.report;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.SetUtils;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/**
 * AJ 報表 Mapper
 *
 * 約定：
 * 1. 按編號、編碼的讀寫都帶型別條件（types 是呼叫方所屬功能域允許的型別），列印介面碰不到報表行，反過來也一樣
 * 2. 列表、後設資料查詢不讀 content 列，只有 selectWithContent 開頭的方法讀
 * 3. 版本號用顯式條件更新；Service 不直接呼叫 updateById、deleteById
 *
 * @author 芋道原始碼
 */
@Mapper
public interface AjReportMapper extends BaseMapperX<AjReportDO> {

    /**
     * 後設資料查詢（詳情）不讀的屬性：設計內容
     */
    Set<String> META_EXCLUDE_PROPERTIES = Collections.singleton("content");
    /**
     * 列表不讀的屬性：除設計內容外，再排除預設引數、可見範圍及名單（AjReportRespVO 有名單欄位，列表不能因共用而返回）
     */
    Set<String> PAGE_EXCLUDE_PROPERTIES = Collections.unmodifiableSet(
            SetUtils.asSet("content", "setParam", "viewScope", "viewUserIds", "viewRoleIds"));

    /**
     * 報表列表：大屏、文件、列印範本共用，types 為呼叫方所屬功能域允許的型別
     *
     * 查詢列見 {@link #PAGE_EXCLUDE_PROPERTIES}，含關聯的資料集編碼 setCodes；按更新時間、編號倒序
     */
    default PageResult<AjReportDO> selectPage(AjReportPageReqVO reqVO, Collection<String> types) {
        return selectPage(reqVO, metaQuery(new LambdaQueryWrapperX<AjReportDO>(), PAGE_EXCLUDE_PROPERTIES)
                .likeIfPresent(AjReportDO::getName, reqVO.getName())
                .likeIfPresent(AjReportDO::getCode, reqVO.getCode())
                .likeIfPresent(AjReportDO::getAuthor, reqVO.getAuthor())
                .in(AjReportDO::getType, types)
                .eqIfPresent(AjReportDO::getType, reqVO.getType())
                .orderByDesc(AjReportDO::getUpdateTime)
                .orderByDesc(AjReportDO::getId));
    }

    default AjReportDO selectMetaById(Long id, Collection<String> types) {
        return selectOne(metaQuery(new LambdaQueryWrapperX<AjReportDO>()).eq(AjReportDO::getId, id).in(AjReportDO::getType, types));
    }

    /**
     * 按編碼查後設資料，不限型別：只給看表入口、分享定位、編碼查重用
     */
    default AjReportDO selectMetaByCode(String code) {
        return selectOne(metaQuery(new LambdaQueryWrapperX<AjReportDO>()).eq(AjReportDO::getCode, code));
    }

    default AjReportDO selectWithContentById(Long id, Collection<String> types) {
        return selectOne(new LambdaQueryWrapperX<AjReportDO>().eq(AjReportDO::getId, id).in(AjReportDO::getType, types));
    }

    default AjReportDO selectWithContentByCode(String code, Collection<String> types) {
        return selectOne(new LambdaQueryWrapperX<AjReportDO>().eq(AjReportDO::getCode, code).in(AjReportDO::getType, types));
    }

    /**
     * 按版本號條件更新，並把版本號加一：修改基本資訊、儲存設計內容、修改列印範本都走這裡，同一張報表共用一個版本號
     *
     * @param updateObj 只帶要改的列；編號、編碼、型別、版本號必須為 null
     * @param version   呼叫方開啟頁面時拿到的版本號
     * @return 影響行數，0 表示報表不存在（已刪除、型別不符）或版本號不一致
     */
    default int updateByIdAndVersion(AjReportDO updateObj, Long id, Collection<String> types, Integer version) {
        return update(updateObj, new LambdaUpdateWrapper<AjReportDO>()
                .eq(AjReportDO::getId, id).in(AjReportDO::getType, types)
                .eq(AjReportDO::getVersion, version)
                .setIncrBy(AjReportDO::getVersion, 1));
    }

    /**
     * 邏輯刪除，帶型別條件；刪除後同編碼可以重新建立（唯一索引建在只對未刪除行有值的生成列上）
     */
    default int deleteByIdAndTypes(Long id, Collection<String> types) {
        return delete(new LambdaQueryWrapperX<AjReportDO>().eq(AjReportDO::getId, id).in(AjReportDO::getType, types));
    }

    /**
     * 下載次數加一；update_time 原樣寫回，避免 MySQL 的 ON UPDATE CURRENT_TIMESTAMP 讓列表因下載重排。不動版本號
     */
    default int updateDownloadCountIncr(String code, Collection<String> types) {
        return update(null, new LambdaUpdateWrapper<AjReportDO>()
                .eq(AjReportDO::getCode, code).in(AjReportDO::getType, types)
                .setIncrBy(AjReportDO::getDownloadCount, 1)
                .setSql("update_time = update_time"));
    }

    /**
     * 後設資料查詢：除 content 以外的全部列
     */
    default LambdaQueryWrapperX<AjReportDO> metaQuery(LambdaQueryWrapperX<AjReportDO> wrapper) {
        return metaQuery(wrapper, META_EXCLUDE_PROPERTIES);
    }

    /**
     * 查詢除 excludeProperties 以外的全部列（主鍵總會查）
     */
    default LambdaQueryWrapperX<AjReportDO> metaQuery(LambdaQueryWrapperX<AjReportDO> wrapper, Set<String> excludeProperties) {
        wrapper.select(AjReportDO.class, field -> !excludeProperties.contains(field.getProperty()));
        return wrapper;
    }

}
