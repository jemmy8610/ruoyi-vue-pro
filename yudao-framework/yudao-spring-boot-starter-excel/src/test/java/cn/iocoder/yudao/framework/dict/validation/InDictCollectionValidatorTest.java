package cn.iocoder.yudao.framework.dict.validation;

import cn.iocoder.yudao.framework.common.biz.system.dict.DictDataCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import cn.iocoder.yudao.framework.dict.core.DictFrameworkUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InDictCollectionValidator} 的單元測試
 *
 * @author 芋道原始碼
 */
public class InDictCollectionValidatorTest extends BaseMockitoUnitTest {

    @Mock
    private DictDataCommonApi dictDataApi;
    @Mock
    private ConstraintValidatorContext context;

    private InDictCollectionValidator validator;

    @BeforeEach
    public void setUp() {
        DictFrameworkUtils.init(dictDataApi);
        DictFrameworkUtils.clearCache();
        // 初始化驗證器
        InDict annotation = mock(InDict.class);
        when(annotation.type()).thenReturn("animal");
        validator = new InDictCollectionValidator();
        validator.initialize(annotation);
    }

    @Test
    public void testIsValid_nullOrEmpty() {
        // 呼叫，並斷言
        assertTrue(validator.isValid(null, context));
        assertTrue(validator.isValid(Collections.emptyList(), context));
        // 斷言：不查詢字典，也不改提示語
        verifyNoInteractions(dictDataApi, context);
    }

    @Test
    public void testIsValid_ignoreCase() {
        // mock 方法
        mockDictData("cat", "dog");

        // 呼叫，並斷言
        assertTrue(validator.isValid(Arrays.asList("CAT", "dog"), context));
    }

    @Test
    public void testIsValid_nullElement() {
        // mock 方法：字典值帶 $ 和反斜線，提示語中要原樣保留
        mockDictData("a$1", "b\\c");
        when(context.getDefaultConstraintMessageTemplate()).thenReturn("必須在指定範圍 {value}");
        ConstraintValidatorContext.ConstraintViolationBuilder builder =
                mock(ConstraintValidatorContext.ConstraintViolationBuilder.class);
        when(context.buildConstraintViolationWithTemplate(eq("必須在指定範圍 [a$1, b\\c]"))).thenReturn(builder);

        // 呼叫，並斷言
        assertFalse(validator.isValid(Arrays.asList("a$1", null), context));
        verify(context).disableDefaultConstraintViolation();
        verify(builder).addConstraintViolation();
    }

    private void mockDictData(String... values) {
        List<DictDataRespDTO> dictDatas = new ArrayList<>();
        for (String value : values) {
            dictDatas.add(randomPojo(DictDataRespDTO.class, o -> o.setDictType("animal").setValue(value)));
        }
        when(dictDataApi.getDictDataList(eq("animal"))).thenReturn(dictDatas);
    }

}
