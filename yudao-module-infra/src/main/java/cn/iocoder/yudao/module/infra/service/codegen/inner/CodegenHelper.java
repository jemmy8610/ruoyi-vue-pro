package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.excel.core.convert.JsonConvert;
import cn.iocoder.yudao.framework.excel.core.convert.MultiDictConvert;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenColumnHtmlTypeEnum;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.anyMatch;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.filterList;

/**
 * 程式碼產生的範本 Helper
 *
 * 由 {@link CodegenEngine} 建立例項，繫結到 vm 範本的 codegenHelper 變數，用於承載範本中的通用判斷邏輯，
 * 避免各個 vm 範本分別判斷，導致後端、前端生成的程式碼不一致。
 *
 * 目前包含：
 * 一、【集合（多選）欄位】的邏輯，規則如下：
 *   1. htmlType 為 checkbox 核取方塊，javaType 為 String、Integer、Long
 *   2. javaType 保留元素型別，生成程式碼時派生為 List&lt;T&gt;
 *   3. 資料庫使用 varchar / text 儲存 JSON 陣列字串（例如 ["a","b"]、[1,2]），透過 MyBatis Plus 的 Jackson3TypeHandler 轉換
 * 二、【表單：元件按需匯入】的邏輯：判斷表單使用到的元件、必填驗證等，避免生成未使用的 import
 *
 * @author 芋道原始碼
 */
public class CodegenHelper {

    /**
     * Excel 轉換器的使用場景：Response VO 匯出（listOperationResult 欄位）
     */
    public static final String EXCEL_SCENE_RESP = "resp";
    /**
     * Excel 轉換器的使用場景：Excel 匯入 VO（createOperation 欄位）
     */
    public static final String EXCEL_SCENE_IMPORT = "import";

    // ==================== 集合欄位：判斷 ====================

    /**
     * 判斷欄位是否為集合（多選）欄位
     *
     * @param column 欄位
     * @return 是否集合欄位
     */
    public boolean isCollection(CodegenColumnDO column) {
        return CodegenColumnHtmlTypeEnum.CHECKBOX.getType().equals(column.getHtmlType())
                && StrUtil.equalsAny(column.getJavaType(), "String", "Integer", "Long");
    }

    /**
     * 判斷欄位是否為 Long 元素的集合欄位
     *
     * 前端使用字串表示 Long 元素（字典選項、表單回顯），避免超過 JavaScript 安全整數（2^53 - 1）後精度丟失；
     * 後端 Jackson 反序列化時，會將字串轉換為 Long，序列化時也會將超過安全範圍的 Long 輸出為字串
     *
     * @param column 欄位
     * @return 是否 Long 元素的集合欄位
     */
    public boolean isLongCollection(CodegenColumnDO column) {
        return isCollection(column) && "Long".equals(column.getJavaType());
    }

    /**
     * 判斷欄位陣列中，是否存在集合欄位
     *
     * 用於 DO 判斷是否開啟 autoResultMap 等
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasCollection(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, this::isCollection);
    }

    /**
     * 判斷欄位陣列中，是否存在作為查詢條件的集合欄位
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasCollectionListCondition(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, column -> BooleanUtil.isTrue(column.getListOperation()) && isCollection(column));
    }

    /**
     * 判斷欄位陣列中，是否存在使用字典、並且在列表中展示的集合欄位
     *
     * 用於前端判斷是否需要引入 getDictLabel 等
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasCollectionDictListResult(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, column -> BooleanUtil.isTrue(column.getListOperationResult())
                && StrUtil.isNotEmpty(column.getDictType()) && isCollection(column));
    }

    /**
     * 判斷多個子表的欄位陣列中，是否存在使用字典、並且在列表中展示的集合欄位
     *
     * @param subColumnsList 子表的欄位陣列的陣列
     * @return 是否存在
     */
    public boolean hasSubCollectionDictListResult(Collection<? extends Collection<CodegenColumnDO>> subColumnsList) {
        return CollUtil.isNotEmpty(subColumnsList) && anyMatch(subColumnsList, this::hasCollectionDictListResult);
    }

    // ==================== 集合欄位：表單 ====================

    /**
     * 獲得表單（新增或修改）中的集合欄位
     *
     * 用於前端表單回顯時，將歷史資料的 null 歸一化為空陣列等
     *
     * @param columns 欄位陣列
     * @return 集合欄位陣列
     */
    public List<CodegenColumnDO> getCollectionFormColumns(Collection<CodegenColumnDO> columns) {
        return filterList(columns, this::isCollectionFormColumn);
    }

    /**
     * 判斷欄位陣列中，是否存在表單（新增或修改）中的集合欄位
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasCollectionFormColumn(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, this::isCollectionFormColumn);
    }

    /**
     * 判斷多個子表的欄位陣列中，是否存在表單（新增或修改）中的集合欄位
     *
     * @param subColumnsList 子表的欄位陣列的陣列
     * @return 是否存在
     */
    public boolean hasSubCollectionFormColumn(Collection<? extends Collection<CodegenColumnDO>> subColumnsList) {
        return CollUtil.isNotEmpty(subColumnsList) && anyMatch(subColumnsList, this::hasCollectionFormColumn);
    }

    private boolean isCollectionFormColumn(CodegenColumnDO column) {
        return isFormColumn(column) && isCollection(column);
    }

    // ==================== 集合欄位：型別 ====================

    /**
     * 獲得欄位在 DO、Save/Resp/Import VO 中的 Java 型別
     *
     * 集合欄位返回 List&lt;元素型別&gt;，其它欄位返回 javaType 本身
     *
     * @param column 欄位
     * @return Java 型別
     */
    public String getJavaType(CodegenColumnDO column) {
        return isCollection(column) ? "List<" + column.getJavaType() + ">" : column.getJavaType();
    }

    /**
     * 獲得集合欄位在 TypeScript 中的型別
     *
     * 注意：Long 元素在前端使用字串表示，但是介面返回的未超過安全範圍的 Long 仍然是 number，所以使用 (number | string)[]，
     * 參見 {@link #isLongCollection(CodegenColumnDO)} 方法
     *
     * @param column 欄位
     * @return TypeScript 型別，例如說 string[]、number[]、(number | string)[]
     */
    public String getCollectionTsType(CodegenColumnDO column) {
        if ("String".equals(column.getJavaType())) {
            return "string[]";
        }
        return isLongCollection(column) ? "(number | string)[]" : "number[]";
    }

    // ==================== 集合欄位：Excel ====================

    /**
     * 獲得集合欄位的 Excel 轉換器類名（簡單類名）
     *
     * 1. 設定資料字典：{@link MultiDictConvert}，Excel 中使用“、”分隔的字典標籤，支援匯入、匯出
     * 2. 未設定資料字典：{@link JsonConvert}，Excel 中使用 JSON 陣列，僅支援匯出
     *
     * @param column 欄位
     * @return 轉換器類名；非集合欄位返回 null
     */
    public String getExcelConverter(CodegenColumnDO column) {
        Class<?> converterClass = getExcelConverterClass(column);
        return converterClass != null ? converterClass.getSimpleName() : null;
    }

    /**
     * 獲得集合欄位需要 import 的 Excel 轉換器類名（全類名）
     *
     * @param columns 欄位陣列
     * @param scene   使用場景，參見 {@link #EXCEL_SCENE_RESP}、{@link #EXCEL_SCENE_IMPORT}；其它值表示全部欄位
     * @return 轉換器全類名陣列，已去重、排序
     */
    public List<String> getExcelConverterClassNames(Collection<CodegenColumnDO> columns, String scene) {
        List<CodegenColumnDO> sceneColumns = filterList(columns, column -> isExcelSceneColumn(column, scene));
        Set<Class<?>> converterClasses = convertSet(sceneColumns, this::getExcelConverterClass); // 去重，並忽略 null（非集合欄位）
        List<String> classNames = convertList(converterClasses, Class::getName); // 顯式宣告型別，避免巢狀呼叫時泛型推斷為 Object
        return CollUtil.sort(classNames, Comparator.naturalOrder());
    }

    /**
     * 判斷欄位是否在指定 Excel 場景中出現
     *
     * 匯出場景取列表結果中返回的欄位，匯入場景取新增時填寫的欄位，其它場景取全部欄位。
     *
     * @param column 欄位
     * @param scene  使用場景
     * @return 是否出現
     */
    private boolean isExcelSceneColumn(CodegenColumnDO column, String scene) {
        if (EXCEL_SCENE_RESP.equals(scene)) {
            return BooleanUtil.isTrue(column.getListOperationResult());
        }
        if (EXCEL_SCENE_IMPORT.equals(scene)) {
            return BooleanUtil.isTrue(column.getCreateOperation());
        }
        return true;
    }

    /**
     * 獲得集合欄位的 Excel 轉換器
     *
     * 設定了字典的集合欄位使用 MultiDictConvert，未設定字典的使用 JsonConvert。
     *
     * @param column 欄位
     * @return 轉換器類。非集合欄位不需要轉換器，返回 null
     */
    private Class<?> getExcelConverterClass(CodegenColumnDO column) {
        if (!isCollection(column)) {
            return null;
        }
        return StrUtil.isNotEmpty(column.getDictType()) ? MultiDictConvert.class : JsonConvert.class;
    }

    // ==================== 表單：元件按需匯入 ====================

    /**
     * 判斷表單（新增或修改）中，是否存在指定 htmlType 的欄位
     *
     * 用於前端按需 import 表單元件，避免生成未使用的 import，導致 TypeScript noUnusedLocals 驗證失敗。
     * 注意：主鍵不會渲染為 input 文字框，所以不計入
     *
     * @param columns  欄位陣列
     * @param htmlType 顯示型別，參見 {@link CodegenColumnHtmlTypeEnum}
     * @return 是否存在
     */
    public boolean hasFormHtmlType(Collection<CodegenColumnDO> columns, String htmlType) {
        return anyMatch(columns, column -> isFormColumn(column) && StrUtil.equals(column.getHtmlType(), htmlType)
                && !(BooleanUtil.isTrue(column.getPrimaryKey()) && CodegenColumnHtmlTypeEnum.INPUT.getType().equals(htmlType)));
    }

    /**
     * 判斷表單（新增或修改）中，是否存在使用資料字典的 select、radio、checkbox 欄位
     *
     * 用於前端按需 import DICT_TYPE、getDictOptions
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasFormDict(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, column -> isFormColumn(column) && StrUtil.isNotEmpty(column.getDictType())
                && StrUtil.equalsAny(column.getHtmlType(), CodegenColumnHtmlTypeEnum.SELECT.getType(),
                CodegenColumnHtmlTypeEnum.RADIO.getType(), CodegenColumnHtmlTypeEnum.CHECKBOX.getType()));
    }

    /**
     * 判斷表單（新增或修改）中，是否存在必填（非空）的欄位。注意：主鍵不計入
     *
     * 用於前端按需生成必填驗證，以及對應的 import
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasFormRequiredColumn(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, column -> isFormColumn(column) && !BooleanUtil.isTrue(column.getNullable())
                && !BooleanUtil.isTrue(column.getPrimaryKey()));
    }

    /**
     * 判斷表單（新增或修改）中，是否存在日期欄位（javaType 為 Date、LocalDate、LocalDateTime）
     *
     * 用於 Vben 前端的 API 按需 import Dayjs 型別
     *
     * @param columns 欄位陣列
     * @return 是否存在
     */
    public boolean hasFormDateColumn(Collection<CodegenColumnDO> columns) {
        return anyMatch(columns, column -> isFormColumn(column)
                && StrUtil.equalsAnyIgnoreCase(column.getJavaType(), "Date", "LocalDate", "LocalDateTime"));
    }

    /**
     * 判斷多個子表的欄位陣列中，是否存在表單（新增或修改）中的日期欄位
     *
     * @param subColumnsList 子表的欄位陣列的陣列
     * @return 是否存在
     */
    public boolean hasSubFormDateColumn(Collection<? extends Collection<CodegenColumnDO>> subColumnsList) {
        return CollUtil.isNotEmpty(subColumnsList) && anyMatch(subColumnsList, this::hasFormDateColumn);
    }

    /**
     * 獲得排除指定欄位後的欄位陣列
     *
     * 用於主子表的子表表單：子表的 join 欄位由主表關聯，不會渲染為表單元件，所以需要排除後再判斷
     *
     * @param columns 欄位陣列
     * @param exclude 排除的欄位
     * @return 欄位陣列
     */
    public List<CodegenColumnDO> excludeColumn(Collection<CodegenColumnDO> columns, CodegenColumnDO exclude) {
        return filterList(columns, column -> column != exclude);
    }

    private static boolean isFormColumn(CodegenColumnDO column) {
        return BooleanUtil.isTrue(column.getCreateOperation()) || BooleanUtil.isTrue(column.getUpdateOperation());
    }

}
