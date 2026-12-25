package cn.iocoder.yudao.framework.test.core.util;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.iocoder.yudao.framework.common.exception.ErrorCode;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 單元測試，assert 斷言工具類
 *
 * @author 芋道原始碼
 */
public class AssertUtils {

    /**
     * 比對兩個物件的屬性是否一致
     *
     * 注意，如果 expected 存在的屬性，actual 不存在的時候，會進行忽略
     *
     * @param expected 期望物件
     * @param actual 實際物件
     * @param ignoreFields 忽略的屬性陣列
     */
    public static void assertPojoEquals(Object expected, Object actual, String... ignoreFields) {
        Field[] expectedFields = ReflectUtil.getFields(expected.getClass());
        Arrays.stream(expectedFields).forEach(expectedField -> {
            // 忽略 jacoco 自動生成的 $jacocoData 屬性的情況
            if (expectedField.isSynthetic()) {
                return;
            }
            // 如果是忽略的屬性，則不進行比對
            if (ArrayUtil.contains(ignoreFields, expectedField.getName())) {
                return;
            }
            // 忽略不存在的屬性
            Field actualField = ReflectUtil.getField(actual.getClass(), expectedField.getName());
            if (actualField == null) {
                return;
            }
            // 比對
            Assertions.assertEquals(
                    ReflectUtil.getFieldValue(expected, expectedField),
                    ReflectUtil.getFieldValue(actual, actualField),
                    String.format("Field(%s) 不匹配", expectedField.getName())
            );
        });
    }

    /**
     * 比對兩個物件的屬性是否一致
     *
     * 注意，如果 expected 存在的屬性，actual 不存在的時候，會進行忽略
     *
     * @param expected 期望物件
     * @param actual 實際物件
     * @param ignoreFields 忽略的屬性陣列
     * @return 是否一致
     */
    public static boolean isPojoEquals(Object expected, Object actual, String... ignoreFields) {
        Field[] expectedFields = ReflectUtil.getFields(expected.getClass());
        return Arrays.stream(expectedFields).allMatch(expectedField -> {
            // 忽略 jacoco 自動生成的 $jacocoData 屬性的情況
            if (expectedField.isSynthetic()) {
                return true;
            }
            // 如果是忽略的屬性，則不進行比對
            if (ArrayUtil.contains(ignoreFields, expectedField.getName())) {
                return true;
            }
            // 忽略不存在的屬性
            Field actualField = ReflectUtil.getField(actual.getClass(), expectedField.getName());
            if (actualField == null) {
                return true;
            }
            return Objects.equals(ReflectUtil.getFieldValue(expected, expectedField),
                    ReflectUtil.getFieldValue(actual, actualField));
        });
    }

    /**
     * 執行方法，驗證丟擲的 Service 是否符合條件
     *
     * @param executable 業務異常
     * @param errorCode 錯誤碼物件
     * @param messageParams 訊息引數
     */
    public static void assertServiceException(Executable executable, ErrorCode errorCode, Object... messageParams) {
        // 呼叫方法，並驗證錯誤碼
        ServiceException serviceException = assertServiceExceptionCode(executable, errorCode);
        // 驗證錯誤提示
        String message = ServiceExceptionUtil.doFormat(errorCode.getCode(), errorCode.getMsg(), messageParams);
        Assertions.assertEquals(message, serviceException.getMessage(), "錯誤提示不匹配");
    }

    /**
     * 執行方法，驗證丟擲的 Service 異常的錯誤碼；只驗證錯誤碼，不驗證錯誤提示
     *
     * 適用於錯誤提示帶執行時資訊（例如說，資料庫驅動、指令碼引擎的報錯）的場景，可透過返回的異常繼續斷言提示中的片段
     *
     * @param executable 業務異常
     * @param errorCode 錯誤碼物件
     * @return 業務異常
     */
    public static ServiceException assertServiceExceptionCode(Executable executable, ErrorCode errorCode) {
        // 呼叫方法
        ServiceException serviceException = assertThrows(ServiceException.class, executable);
        // 驗證錯誤碼
        Assertions.assertEquals(errorCode.getCode(), serviceException.getCode(),
                "錯誤碼不匹配，實際提示：" + serviceException.getMessage());
        return serviceException;
    }

}
