package cn.iocoder.yudao.framework.encrypt;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.asymmetric.KeyType;
import cn.hutool.crypto.asymmetric.RSA;
import cn.hutool.crypto.symmetric.AES;
import org.junit.jupiter.api.Test;

import java.security.interfaces.RSAPublicKey;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 各種 API 加解密的測試類：驗證金鑰生成的配對關係，以及與 ApiEncryptFilter 一致的加解密方式。
 *
 * 不輸出任何金鑰、密文；如需生成金鑰，可參考 {@link #testGenerateAsymmetric()} 的生成方式自行取得。
 *
 * @author 芋道原始碼
 */
public class ApiEncryptTest {

    private static final String BODY = "{\n" +
            "  \"username\": \"admin\",\n" +
            "  \"password\": \"admin123\",\n" +
            "  \"uuid\": \"3acd87a09a4f48fb9118333780e94883\",\n" +
            "  \"code\": \"1024\"\n" +
            "}";

    @Test
    public void testGenerateAsymmetric() {
        // 請求的金鑰：前端用公鑰加密，後端（requestKey）用私鑰解密
        RSA requestRsa = SecureUtil.rsa();
        String requestClientKey = requestRsa.getPublicKeyBase64();
        String requestServerKey = requestRsa.getPrivateKeyBase64();
        // 響應的金鑰：後端（responseKey）用公鑰加密，前端用私鑰解密
        RSA responseRsa = new RSA();
        String responseClientKey = responseRsa.getPrivateKeyBase64();
        String responseServerKey = responseRsa.getPublicKeyBase64();

        // 斷言：請求金鑰配對（與 ApiEncryptFilter 的 SecureUtil.rsa(requestKey, null) 一致）
        String requestEncrypt = SecureUtil.rsa(null, requestClientKey).encryptBase64(BODY, KeyType.PublicKey);
        assertEquals(BODY, SecureUtil.rsa(requestServerKey, null).decryptStr(requestEncrypt, KeyType.PrivateKey));
        // 斷言：響應金鑰配對（與 ApiEncryptFilter 的 SecureUtil.rsa(null, responseKey) 一致）
        String responseEncrypt = SecureUtil.rsa(null, responseServerKey).encryptBase64(BODY, KeyType.PublicKey);
        assertEquals(BODY, SecureUtil.rsa(responseClientKey, null).decryptStr(responseEncrypt, KeyType.PrivateKey));
        // 斷言：請求、響應是兩套獨立的金鑰
        assertNotEquals(requestClientKey, responseServerKey);
        assertNotEquals(requestServerKey, responseClientKey);
    }

    @Test
    public void testGenerateSymmetric_aes() {
        // AES 金鑰可選 32、24、16 位，前後端金鑰一致
        String key = RandomUtil.randomNumbers(32);
        assertEquals(32, key.length());
        AES aes = SecureUtil.aes(StrUtil.utf8Bytes(key));

        String encrypt = aes.encryptBase64(BODY);
        assertEquals(BODY, SecureUtil.aes(StrUtil.utf8Bytes(key)).decryptStr(encrypt));
    }

    @Test
    public void testEncrypt_aes() {
        String key = "52549111389893486934626385991395";
        AES aes = SecureUtil.aes(StrUtil.utf8Bytes(key));

        String encrypt = aes.encryptBase64(BODY);
        // 斷言：密文為 16 位元組分組，且與明文不同
        byte[] encryptBytes = Base64.decode(encrypt);
        assertEquals(0, encryptBytes.length % 16);
        assertTrue(encryptBytes.length > StrUtil.utf8Bytes(BODY).length);
        assertFalse(encrypt.contains("admin123"));
        // 斷言：相同金鑰下加密結果穩定，且能解密回原文
        assertEquals(encrypt, SecureUtil.aes(StrUtil.utf8Bytes(key)).encryptBase64(BODY));
        assertEquals(BODY, SecureUtil.aes(StrUtil.utf8Bytes(key)).decryptStr(encrypt));
    }

    @Test
    public void testEncrypt_rsa() {
        String key = "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQCls2rIpnGdYnLFgz1XU13GbNQ5DloyPpvW00FPGjqn5Z6JpK+kDtVlnkhwR87iRrE5Vf2WNqRX6vzbLSgveIQY8e8oqGCb829myjf1MuI+ZzN4ghf/7tEYhZJGPI9AbfxFqBUzm+kR3/HByAI22GLT96WM26QiMK8n3tIP/yiLswIDAQAB";
        RSA rsa = SecureUtil.rsa(null, key);
        // 斷言：示例公鑰為 1024 位 RSA 公鑰
        assertEquals(1024, ((RSAPublicKey) rsa.getPublicKey()).getModulus().bitLength());

        String encrypt = rsa.encryptBase64(BODY, KeyType.PublicKey);
        // 斷言：明文不超過 117 位元組，密文為一個 128 位元組分組
        assertEquals(128, Base64.decode(encrypt).length);
        // 斷言：PKCS#1 填充帶隨機數，兩次加密結果不同
        assertNotEquals(encrypt, rsa.encryptBase64(BODY, KeyType.PublicKey));
    }

}
