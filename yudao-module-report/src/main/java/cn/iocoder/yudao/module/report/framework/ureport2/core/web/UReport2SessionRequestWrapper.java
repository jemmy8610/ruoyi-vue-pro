package cn.iocoder.yudao.module.report.framework.ureport2.core.web;

import cn.hutool.core.util.IdUtil;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpSession;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.web.util.WebUtils;

import java.util.Enumeration;
import java.util.Objects;

/**
 * 為 UReport2 提供穩定 Session 編號的 {@link HttpServletRequest} 包裝類
 *
 * UReport2 的未儲存預覽（TempObjectCache）、圖表資料（HttpSessionReportCache）以 getSession().getId() 作為快取 key。
 * 但 Spring Security 的 SessionManagementFilter 在每次 token 認證後，都會呼叫 changeSessionId() 防護會話固定，
 * 導致物理 Session 編號每個請求都變化，UReport2 讀取不到上一個請求寫入的快取。
 *
 * 因此，返回的 Session 的 getId() 替換為儲存在真實 Session 屬性中的隨機編號：
 * 1. 物理 Session 編號輪換時，屬性隨 Session 保留，編號保持不變
 * 2. 同一個 Session 內登入使用者或租戶變化時，重新生成編號，不會讀取到其它身份的快取
 *
 * 其它方法均委託給真實 Session，物理 Session 仍由容器與 Spring Security 管理
 *
 * @author 芋道原始碼
 */
public class UReport2SessionRequestWrapper extends HttpServletRequestWrapper {

    static final String IDENTITY_ATTRIBUTE = UReport2SessionRequestWrapper.class.getName() + ".IDENTITY";
    static final String ID_ATTRIBUTE = UReport2SessionRequestWrapper.class.getName() + ".ID";

    /**
     * 登入身份，見 {@link #buildIdentity(LoginUser)}
     */
    private final String identity;

    public UReport2SessionRequestWrapper(HttpServletRequest request, LoginUser loginUser) {
        super(request);
        this.identity = buildIdentity(loginUser);
    }

    /**
     * 生成登入身份，由使用者型別、使用者編號、租戶編號組成；身份不同，UReport2 看到的 Session 編號也不同
     *
     * @param loginUser 登入使用者
     * @return 登入身份
     */
    static String buildIdentity(LoginUser loginUser) {
        return loginUser.getUserType() + ":" + loginUser.getId() + ":" + loginUser.getTenantId();
    }

    @Override
    public HttpSession getSession() {
        return getSession(true);
    }

    @Override
    public HttpSession getSession(boolean create) {
        HttpSession session = super.getSession(create);
        if (session == null) {
            return null;
        }
        return new UReport2HttpSession(session, getOrCreateId(session));
    }

    /**
     * 獲得 UReport2 看到的 Session 編號，不存在時建立
     *
     * 編號儲存在真實 Session 的屬性中，所以物理 Session 編號輪換後保持不變；
     * 如果 Session 中記錄的登入身份與目前不一致（例如說切換了使用者、租戶），則重新生成，避免讀取到其它身份的快取。
     * 透過 Session 互斥鎖，保證同一個 Session 的併發請求拿到同一個編號
     *
     * @param session 真實 Session
     * @return Session 編號
     */
    private String getOrCreateId(HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            String id = (String) session.getAttribute(ID_ATTRIBUTE);
            if (id != null && Objects.equals(identity, session.getAttribute(IDENTITY_ATTRIBUTE))) {
                return id;
            }
            // 首次訪問，或者登入身份變化：重新生成編號
            id = IdUtil.fastSimpleUUID();
            session.setAttribute(IDENTITY_ATTRIBUTE, identity);
            session.setAttribute(ID_ATTRIBUTE, id);
            return id;
        }
    }

    /**
     * 替換 getId() 的 {@link HttpSession} 實現類，其它方法委託給真實 Session
     *
     * @author 芋道原始碼
     */
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static class UReport2HttpSession implements HttpSession {

        private final HttpSession session;
        private final String id;

        @Override
        public String getId() {
            return id;
        }

        @Override
        public long getCreationTime() {
            return session.getCreationTime();
        }

        @Override
        public long getLastAccessedTime() {
            return session.getLastAccessedTime();
        }

        @Override
        public ServletContext getServletContext() {
            return session.getServletContext();
        }

        @Override
        public void setMaxInactiveInterval(int interval) {
            session.setMaxInactiveInterval(interval);
        }

        @Override
        public int getMaxInactiveInterval() {
            return session.getMaxInactiveInterval();
        }

        @Override
        public Object getAttribute(String name) {
            return session.getAttribute(name);
        }

        @Override
        public Enumeration<String> getAttributeNames() {
            return session.getAttributeNames();
        }

        @Override
        public void setAttribute(String name, Object value) {
            session.setAttribute(name, value);
        }

        @Override
        public void removeAttribute(String name) {
            session.removeAttribute(name);
        }

        @Override
        public void invalidate() {
            session.invalidate();
        }

        @Override
        public boolean isNew() {
            return session.isNew();
        }

    }

}
