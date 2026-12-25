package cn.iocoder.yudao.module.report.framework.ureport2.core.web;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link UReport2SessionRequestWrapper} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class UReport2SessionRequestWrapperTest {

    @Test
    public void testGetSession_stableIdAfterChangeSessionId() {
        // 準備引數
        MockHttpServletRequest request = new MockHttpServletRequest();
        LoginUser loginUser = buildLoginUser(1L, 1L, UserTypeEnum.ADMIN);

        // 呼叫：首次訪問，生成編號
        HttpSession session = new UReport2SessionRequestWrapper(request, loginUser).getSession();
        String id = session.getId();
        // 斷言：編號儲存在真實 Session 的屬性中，與物理 Session 編號不同
        assertNotNull(id);
        assertNotEquals(request.getSession().getId(), id);
        assertEquals(id, request.getSession().getAttribute(UReport2SessionRequestWrapper.ID_ATTRIBUTE));
        assertEquals(UReport2SessionRequestWrapper.buildIdentity(loginUser),
                request.getSession().getAttribute(UReport2SessionRequestWrapper.IDENTITY_ATTRIBUTE));

        // 呼叫：物理 Session 編號輪換後，相同身份再次訪問
        request.changeSessionId();
        String newId = new UReport2SessionRequestWrapper(request, loginUser).getSession().getId();
        // 斷言：編號保持不變
        assertEquals(id, newId);
    }

    @Test
    public void testGetSession_identityChanged() {
        // 準備引數
        MockHttpServletRequest request = new MockHttpServletRequest();
        String id = getSessionId(request, buildLoginUser(1L, 1L, UserTypeEnum.ADMIN));

        // 呼叫，並斷言：使用者編號變化，重新生成編號
        String userChangedId = getSessionId(request, buildLoginUser(2L, 1L, UserTypeEnum.ADMIN));
        assertNotEquals(id, userChangedId);
        // 呼叫，並斷言：租戶編號變化，重新生成編號
        String tenantChangedId = getSessionId(request, buildLoginUser(2L, 2L, UserTypeEnum.ADMIN));
        assertNotEquals(userChangedId, tenantChangedId);
        // 呼叫，並斷言：使用者型別變化，重新生成編號
        String userTypeChangedId = getSessionId(request, buildLoginUser(2L, 2L, UserTypeEnum.MEMBER));
        assertNotEquals(tenantChangedId, userTypeChangedId);
        // 呼叫，並斷言：切換回原身份，也重新生成編號，不會讀取到其它身份的快取
        assertNotEquals(id, getSessionId(request, buildLoginUser(1L, 1L, UserTypeEnum.ADMIN)));
    }

    @Test
    public void testGetSession_notCreate() {
        // 準備引數：沒有 Session
        MockHttpServletRequest request = new MockHttpServletRequest();
        UReport2SessionRequestWrapper wrapper = new UReport2SessionRequestWrapper(request,
                buildLoginUser(1L, 1L, UserTypeEnum.ADMIN));

        // 呼叫，並斷言：不建立 Session
        assertNull(wrapper.getSession(false));
        assertNull(request.getSession(false));
    }

    @Test
    public void testGetSession_delegate() {
        // 準備引數
        MockHttpServletRequest request = new MockHttpServletRequest();
        HttpSession session = new UReport2SessionRequestWrapper(request,
                buildLoginUser(1L, 1L, UserTypeEnum.ADMIN)).getSession();

        // 呼叫：透過包裝後的 Session 讀寫屬性
        session.setAttribute("key", "value");
        // 斷言：委託給真實 Session
        assertEquals("value", request.getSession().getAttribute("key"));
        assertEquals("value", session.getAttribute("key"));
    }

    private static String getSessionId(MockHttpServletRequest request, LoginUser loginUser) {
        return new UReport2SessionRequestWrapper(request, loginUser).getSession().getId();
    }

    private static LoginUser buildLoginUser(Long id, Long tenantId, UserTypeEnum userType) {
        return new LoginUser().setId(id).setTenantId(tenantId).setUserType(userType.getValue());
    }

}
