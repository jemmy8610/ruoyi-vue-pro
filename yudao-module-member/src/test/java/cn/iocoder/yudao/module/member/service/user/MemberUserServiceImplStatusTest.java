package cn.iocoder.yudao.module.member.service.user;

import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.user.MemberUserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link MemberUserServiceImpl} 管理員更新會員狀態的單元測試類：禁用會員時撤銷它的訪問權杖
 *
 * @author 芋道原始碼
 */
class MemberUserServiceImplStatusTest extends BaseMockitoUnitTest {

    @InjectMocks
    private MemberUserServiceImpl userService;

    @Mock
    private MemberUserMapper memberUserMapper;
    @Mock
    private OAuth2TokenCommonApi oauth2TokenApi;

    @Test
    void testUpdateUser_disableRevokesToken() {
        // 準備引數
        Long userId = 1L;
        MemberUserUpdateReqVO reqVO = new MemberUserUpdateReqVO().setId(userId);
        reqVO.setStatus(CommonStatusEnum.DISABLE.getStatus().byteValue());
        // mock 方法（使用者存在）
        when(memberUserMapper.selectById(userId)).thenReturn(MemberUserDO.builder().id(userId).build());

        // 呼叫
        userService.updateUser(reqVO);
        // 斷言
        verify(memberUserMapper).updateById(argThat((MemberUserDO user) -> user.getId().equals(userId)
                && CommonStatusEnum.isDisable(user.getStatus())));
        verify(oauth2TokenApi).removeAccessToken(userId, UserTypeEnum.MEMBER.getValue());
    }

    @Test
    void testUpdateUser_enableKeepsToken() {
        // 準備引數
        Long userId = 1L;
        MemberUserUpdateReqVO reqVO = new MemberUserUpdateReqVO().setId(userId);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus().byteValue());
        // mock 方法（使用者存在）
        when(memberUserMapper.selectById(userId)).thenReturn(MemberUserDO.builder().id(userId).build());

        // 呼叫
        userService.updateUser(reqVO);
        // 斷言
        verify(oauth2TokenApi, never()).removeAccessToken(userId, UserTypeEnum.MEMBER.getValue());
    }

}
