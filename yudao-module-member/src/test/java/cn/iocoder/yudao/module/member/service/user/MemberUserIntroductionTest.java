package cn.iocoder.yudao.module.member.service.user;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.member.controller.app.user.vo.AppMemberUserUpdateReqVO;
import cn.iocoder.yudao.module.member.convert.user.MemberUserConvert;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.user.MemberUserMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * 會員個人簡介的單元測試類：{@link MemberUserServiceImpl} 的更新、請求 VO 的長度驗證、各出口的轉換
 *
 * @author 芋道原始碼
 */
class MemberUserIntroductionTest extends BaseMockitoUnitTest {

    @InjectMocks
    private MemberUserServiceImpl userService;
    @Mock
    private MemberUserMapper memberUserMapper;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"熱愛閱讀\n分享技術"})
    void shouldUpdateIntroductionWithoutChangingOtherFields(String introduction) {
        // 準備引數
        AppMemberUserUpdateReqVO request = new AppMemberUserUpdateReqVO().setIntroduction(introduction);
        // mock 方法（使用者存在）
        when(memberUserMapper.selectById(1L)).thenReturn(MemberUserDO.builder().id(1L).introduction("原簡介").build());

        // 呼叫
        userService.updateUser(1L, request);
        // 斷言：只帶個人簡介，不帶其它欄位
        verify(memberUserMapper).updateById(argThat((MemberUserDO user) -> user.getId().equals(1L)
                && Objects.equals(introduction, user.getIntroduction()) && user.getMobile() == null
                && user.getNickname() == null && user.getAreaId() == null));
    }

    @Test
    void shouldLimitIntroductionTo500Characters() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            // 500 個字元：透過
            AppMemberUserUpdateReqVO request = new AppMemberUserUpdateReqVO().setIntroduction(StrUtil.repeat("簡", 500));
            assertTrue(validator.validate(request).isEmpty());
            // 501 個字元：不透過
            request.setIntroduction(StrUtil.repeat("簡", 501));
            assertTrue(validator.validate(request).stream().anyMatch(v -> v.getPropertyPath().toString().equals("introduction")));
            // 空字串：透過
            request.setIntroduction("");
            assertTrue(validator.validate(request).isEmpty());
        }
    }

    @Test
    void shouldReturnIntroductionToAppAndCms() {
        // 使用者端的兩個出口、模組 API、管理端，轉換後都帶個人簡介
        MemberUserDO user = MemberUserDO.builder().id(1L).introduction("熱愛閱讀").build();
        assertEquals(user.getIntroduction(), MemberUserConvert.INSTANCE.convert(user).getIntroduction());
        assertEquals(user.getIntroduction(), MemberUserConvert.INSTANCE.convert(user, null).getIntroduction());
        assertEquals(user.getIntroduction(), MemberUserConvert.INSTANCE.convert2(user).getIntroduction());
        assertEquals(user.getIntroduction(), MemberUserConvert.INSTANCE.convert03(user).getIntroduction());
    }
}
