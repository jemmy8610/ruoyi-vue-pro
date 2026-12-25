package cn.iocoder.yudao.module.member.api.user;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.module.member.api.user.dto.MemberUserRespDTO;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;

/**
 * 會員使用者的 API 介面
 *
 * @author 芋道原始碼
 */
public interface MemberUserApi {

    /**
     * 獲得會員使用者資訊
     *
     * @param id 使用者編號
     * @return 使用者資訊
     */
    MemberUserRespDTO getUser(Long id);

    /**
     * 獲得會員使用者資訊們
     *
     * @param ids 使用者編號的陣列
     * @return 使用者資訊們
     */
    List<MemberUserRespDTO> getUserList(Collection<Long> ids);

    /**
     * 獲得會員使用者 Map
     *
     * @param ids 使用者編號的陣列
     * @return 會員使用者 Map
     */
    default Map<Long, MemberUserRespDTO> getUserMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        List<MemberUserRespDTO> list = getUserList(ids);
        return convertMap(list, MemberUserRespDTO::getId);
    }

    /**
     * 基於使用者暱稱，模糊匹配使用者列表
     *
     * @param nickname 使用者暱稱，模糊匹配
     * @return 使用者資訊的列表
     */
    List<MemberUserRespDTO> getUserListByNickname(String nickname);

    /**
     * 基於手機號碼，精準匹配使用者
     *
     * @param mobile 手機號碼
     * @return 使用者資訊
     */
    MemberUserRespDTO getUserByMobile(String mobile);

    /**
     * 驗證使用者是否存在
     *
     * @param id 使用者編號
     */
    void validateUser(Long id);

}
