package cn.iocoder.yudao.module.member.service.signin;

import cn.iocoder.yudao.module.member.controller.admin.signin.vo.config.MemberSignInConfigCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.signin.vo.config.MemberSignInConfigUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.signin.MemberSignInConfigDO;

import jakarta.validation.Valid;
import java.util.List;

/**
 * 簽到規則 Service 介面
 *
 * @author QingX
 */
public interface MemberSignInConfigService {

    /**
     * 建立簽到規則
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createSignInConfig(@Valid MemberSignInConfigCreateReqVO createReqVO);

    /**
     * 更新簽到規則
     *
     * @param updateReqVO 更新資訊
     */
    void updateSignInConfig(@Valid MemberSignInConfigUpdateReqVO updateReqVO);

    /**
     * 刪除簽到規則
     *
     * @param id 編號
     */
    void deleteSignInConfig(Long id);

    /**
     * 獲得簽到規則
     *
     * @param id 編號
     * @return 簽到規則
     */
    MemberSignInConfigDO getSignInConfig(Long id);

    /**
     * 獲得簽到規則列表
     *
     * @return 簽到規則列表，按簽到天數升序
     */
    List<MemberSignInConfigDO> getSignInConfigList();

    /**
     * 獲得指定狀態的簽到規則列表
     *
     * @param status 狀態
     * @return 簽到規則列表，按簽到天數升序
     */
    List<MemberSignInConfigDO> getSignInConfigListByStatus(Integer status);

}
