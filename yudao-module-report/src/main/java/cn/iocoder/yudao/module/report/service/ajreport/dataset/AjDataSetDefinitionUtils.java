package cn.iocoder.yudao.module.report.service.ajreport.dataset;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.type.LogicalType;
import lombok.experimental.UtilityClass;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * AJ 資料集定義檔案的工具類：大屏匯入的 dataset.json 與資料集匯入檔案共用同一個嚴格讀取器
 *
 * 只負責解析，格式錯誤丟擲 {@link IOException}，由呼叫方對映成各自的錯誤碼
 *
 * @author 芋道原始碼
 */
@UtilityClass
public class AjDataSetDefinitionUtils {

    /**
     * 資料集定義的讀取器：獨立於宿主 Web 的 ObjectMapper，不做 XSS 等請求字串清理，SQL、指令碼等文字逐字保留；
     * 型別嚴格：不做字串與數字、布林之間的轉換，小數不截斷成整數，末尾不能有多餘內容
     */
    private static final ObjectReader DATA_SET_JSON_READER = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .withCoercionConfig(LogicalType.Textual, config -> config
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail))
            .build().readerFor(new TypeReference<List<AjDataSetDefinitionBO>>() {});

    /**
     * 解析資料集定義：頂層必須是陣列，元素是物件，多餘的欄位忽略
     *
     * @param content 檔案內容
     * @return 資料集定義列表；內容為空或只有空白時返回空列表，內容為 JSON 的 null 時返回 null
     * @throws IOException 不是陣列、元素不是物件、欄位型別不對、末尾有多餘內容等格式錯誤
     */
    public static List<AjDataSetDefinitionBO> parseDataSetDefinitions(byte[] content) throws IOException {
        if (content == null || StrUtil.isBlank(new String(content, StandardCharsets.UTF_8))) {
            return Collections.emptyList();
        }
        try {
            return DATA_SET_JSON_READER.readValue(content);
        } catch (JacksonException ex) {
            throw new IOException(ex.getMessage(), ex);
        }
    }

}
