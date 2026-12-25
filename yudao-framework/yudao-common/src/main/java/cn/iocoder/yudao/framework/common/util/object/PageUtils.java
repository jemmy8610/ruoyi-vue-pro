package cn.iocoder.yudao.framework.common.util.object;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.func.Func1;
import cn.hutool.core.lang.func.LambdaUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.pojo.SortablePageParam;
import cn.iocoder.yudao.framework.common.pojo.SortingField;
import org.springframework.util.Assert;

import java.util.List;

import static java.util.Collections.singletonList;

/**
 * {@link cn.iocoder.yudao.framework.common.pojo.PageParam} 工具類
 *
 * @author 芋道原始碼
 */
public class PageUtils {

    private static final Object[] ORDER_TYPES = new String[]{SortingField.ORDER_ASC, SortingField.ORDER_DESC};

    public static int getStart(PageParam pageParam) {
        return (pageParam.getPageNo() - 1) * pageParam.getPageSize();
    }

    /**
     * 對記憶體列表分頁，不改變列表順序
     *
     * @param pageParam 分頁引數，支援 {@link PageParam#PAGE_SIZE_NONE} 返回全部資料
     * @param list 已排序的完整列表
     * @param <T> 資料型別
     * @return 分頁結果，超出末頁時保留總數並返回空列表
     */
    public static <T> PageResult<T> buildPageResult(PageParam pageParam, List<T> list) {
        if (CollUtil.isEmpty(list)) {
            return PageResult.empty();
        }
        long total = list.size();
        if (PageParam.PAGE_SIZE_NONE.equals(pageParam.getPageSize())) {
            return new PageResult<>(list, total);
        }
        long offset = (long) (pageParam.getPageNo() - 1) * pageParam.getPageSize();
        int fromIndex = (int) Math.min(offset, total);
        int toIndex = (int) Math.min((long) fromIndex + pageParam.getPageSize(), total);
        return new PageResult<>(list.subList(fromIndex, toIndex), total);
    }

    /**
     * 構建排序欄位（預設倒序）
     *
     * @param func 排序欄位的 Lambda 表示式
     * @param <T>  排序欄位所屬的型別
     * @return 排序欄位
     */
    public static <T> SortingField buildSortingField(Func1<T, ?> func) {
        return buildSortingField(func, SortingField.ORDER_DESC);
    }

    /**
     * 構建排序欄位
     *
     * @param func  排序欄位的 Lambda 表示式
     * @param order 排序型別 {@link SortingField#ORDER_ASC} {@link SortingField#ORDER_DESC}
     * @param <T>   排序欄位所屬的型別
     * @return 排序欄位
     */
    public static <T> SortingField buildSortingField(Func1<T, ?> func, String order) {
        Assert.isTrue(ArrayUtil.contains(ORDER_TYPES, order), String.format("欄位的排序型別只能是 %s/%s", ORDER_TYPES));

        String fieldName = LambdaUtil.getFieldName(func);
        return new SortingField(fieldName, order);
    }

    /**
     * 構建預設的排序欄位
     * 如果排序欄位為空，則設定排序欄位；否則忽略
     *
     * @param sortablePageParam 排序分頁查詢引數
     * @param func              排序欄位的 Lambda 表示式
     * @param <T>               排序欄位所屬的型別
     */
    public static <T> void buildDefaultSortingField(SortablePageParam sortablePageParam, Func1<T, ?> func) {
        if (sortablePageParam != null && CollUtil.isEmpty(sortablePageParam.getSortingFields())) {
            sortablePageParam.setSortingFields(singletonList(buildSortingField(func)));
        }
    }

}
