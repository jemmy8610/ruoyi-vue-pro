package cn.iocoder.yudao.module.report.dal.redis.ureport2;

import cn.hutool.core.util.IdUtil;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import static cn.iocoder.yudao.module.report.dal.redis.RedisKeyConstants.UREPORT2_FILE_VERSION;

/**
 * UReport2 報表範本版本號的 Redis DAO
 *
 * 只儲存隨機版本號，不儲存解析後的範本定義：範本定義的物件圖較複雜（表示式、資料來源、圖表等），不適合序列化到 Redis
 *
 * @author 芋道原始碼
 */
@Repository
public class UReport2FileVersionRedisDAO {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 獲得範本的版本號
     *
     * @param tenantId 租戶編號
     * @param file 範本名稱，包含儲存字首
     * @return 版本號；從未儲存、刪除過時為 null
     */
    public String get(Long tenantId, String file) {
        return stringRedisTemplate.opsForValue().get(formatKey(tenantId, file));
    }

    /**
     * 重新整理範本的版本號
     *
     * 在範本儲存、刪除並提交到資料庫之後呼叫
     *
     * @param tenantId 租戶編號
     * @param file 範本名稱，包含儲存字首
     * @return 新的版本號
     */
    public String refresh(Long tenantId, String file) {
        String version = IdUtil.fastSimpleUUID();
        stringRedisTemplate.opsForValue().set(formatKey(tenantId, file), version);
        return version;
    }

    private static String formatKey(Long tenantId, String file) {
        return String.format(UREPORT2_FILE_VERSION, tenantId, file);
    }

}
