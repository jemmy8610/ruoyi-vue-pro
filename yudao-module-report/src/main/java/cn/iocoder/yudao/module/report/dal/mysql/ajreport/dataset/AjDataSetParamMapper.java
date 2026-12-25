package cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetParamDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * AJ 資料集查詢引數 Mapper
 *
 * @author 芋道原始碼
 */
@Mapper
public interface AjDataSetParamMapper extends BaseMapperX<AjDataSetParamDO> {

    default List<AjDataSetParamDO> selectListBySetCode(String setCode) {
        return selectList(new LambdaQueryWrapperX<AjDataSetParamDO>()
                .eq(AjDataSetParamDO::getSetCode, setCode)
                .orderByAsc(AjDataSetParamDO::getSort)
                .orderByAsc(AjDataSetParamDO::getId));
    }

    default int deleteBySetCode(String setCode) {
        return delete(AjDataSetParamDO::getSetCode, setCode);
    }

}
