package cn.iocoder.yudao.framework.common.pojo;

import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.exception.ErrorCode;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;

/**
 * 通用返回
 *
 * @param <T> 資料泛型
 */
@Data
public class CommonResult<T> implements Serializable {

    /**
     * 錯誤碼
     *
     * @see ErrorCode#getCode()
     */
    private Integer code;
    /**
     * 錯誤提示，使用者可閱讀
     *
     * @see ErrorCode#getMsg() ()
     */
    private String msg;
    /**
     * 返回資料
     */
    private T data;

    /**
     * 將傳入的 result 物件，轉換成另外一個泛型結果的物件
     *
     * 因為 A 方法返回的 CommonResult 物件，不滿足呼叫其的 B 方法的返回，所以需要進行轉換。
     *
     * @param result 傳入的 result 物件
     * @param <T> 返回的泛型
     * @return 新的 CommonResult 物件
     */
    public static <T> CommonResult<T> error(CommonResult<?> result) {
        return error(result.getCode(), result.getMsg());
    }

    public static <T> CommonResult<T> error(Integer code, String message) {
        Assert.notEquals(GlobalErrorCodeConstants.SUCCESS.getCode(), code, "code 必須是錯誤的！");
        CommonResult<T> result = new CommonResult<>();
        result.code = code;
        result.msg = message;
        return result;
    }

    public static <T> CommonResult<T> error(ErrorCode errorCode, Object... params) {
        Assert.notEquals(GlobalErrorCodeConstants.SUCCESS.getCode(), errorCode.getCode(), "code 必須是錯誤的！");
        CommonResult<T> result = new CommonResult<>();
        result.code = errorCode.getCode();
        result.msg = ServiceExceptionUtil.doFormat(errorCode.getCode(), errorCode.getMsg(), params);
        return result;
    }

    public static <T> CommonResult<T> error(ErrorCode errorCode) {
        return error(errorCode.getCode(), errorCode.getMsg());
    }

    public static <T> CommonResult<T> success(T data) {
        CommonResult<T> result = new CommonResult<>();
        result.code = GlobalErrorCodeConstants.SUCCESS.getCode();
        result.data = data;
        result.msg = "";
        return result;
    }

    public static boolean isSuccess(Integer code) {
        return ObjUtil.equals(code, GlobalErrorCodeConstants.SUCCESS.getCode());
    }

    @JsonIgnore // 避免 jackson 序列化
    public boolean isSuccess() {
        return isSuccess(code);
    }

    @JsonIgnore // 避免 jackson 序列化
    public boolean isError() {
        return !isSuccess();
    }

    // ========= 和 Exception 異常體系整合 =========

    /**
     * 判斷是否有異常。如果有，則丟擲 {@link ServiceException} 異常
     */
    public void checkError() throws ServiceException {
        if (isSuccess()) {
            return;
        }
        // 業務異常
        throw new ServiceException(code, msg);
    }

    /**
     * 判斷是否有異常。如果有，則丟擲 {@link ServiceException} 異常
     * 如果沒有，則返回 {@link #data} 資料
     */
    @JsonIgnore // 避免 jackson 序列化
    public T getCheckedData() {
        checkError();
        return data;
    }

    public static <T> CommonResult<T> error(ServiceException serviceException) {
        return error(serviceException.getCode(), serviceException.getMessage());
    }

}
