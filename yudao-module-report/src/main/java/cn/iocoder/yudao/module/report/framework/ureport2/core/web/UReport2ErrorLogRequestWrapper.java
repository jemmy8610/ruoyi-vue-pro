package cn.iocoder.yudao.module.report.framework.ureport2.core.web;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.Part;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Map;

/**
 * 記錄 UReport2 異常日誌用的 {@link HttpServletRequest} 包裝類
 *
 * GlobalExceptionHandler 記錄異常日誌時，會讀取全部請求引數、JSON 請求體。而 UReport2 的請求引數包含 token（重新整理權杖）、
 * tenantId、_u，儲存範本時還包含範本內容（可能有資料來源的帳號密碼），都不能寫入日誌。
 *
 * 因此，本包裝類不對外提供請求引數、query string、請求體、上傳檔案；URI、請求方法、請求頭、請求屬性（登入使用者等）仍委託給原請求，用於定位問題。
 * 本包裝類不會讀取原請求的引數和請求體，異常處理後，原請求仍可正常讀取
 *
 * @author 芋道原始碼
 */
public class UReport2ErrorLogRequestWrapper extends HttpServletRequestWrapper {

    public UReport2ErrorLogRequestWrapper(HttpServletRequest request) {
        super(request);
    }

    @Override
    public String getQueryString() {
        return null;
    }

    @Override
    public String getParameter(String name) {
        return null;
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        return Collections.emptyMap();
    }

    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.emptyEnumeration();
    }

    @Override
    public String[] getParameterValues(String name) {
        return null;
    }

    @Override
    public ServletInputStream getInputStream() {
        return new ServletInputStream() {

            @Override
            public boolean isFinished() {
                return true;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
            }

            @Override
            public int read() {
                return -1;
            }

        };
    }

    @Override
    public BufferedReader getReader() {
        return new BufferedReader(new StringReader(""));
    }

    @Override
    public Collection<Part> getParts() {
        return Collections.emptyList();
    }

    @Override
    public Part getPart(String name) {
        return null;
    }

}
