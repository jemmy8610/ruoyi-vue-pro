package cn.iocoder.yudao.module.report.framework.ureport2.core.provider;

import cn.iocoder.yudao.framework.common.util.date.DateUtils;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import cn.iocoder.yudao.module.report.framework.ureport2.core.util.UReport2FileNameUtils;
import cn.iocoder.yudao.module.report.service.ureport2.UReport2FileService;
import com.bstek.ureport.provider.report.ReportFile;
import com.bstek.ureport.provider.report.ReportProvider;
import lombok.RequiredArgsConstructor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.UREPORT2_FILE_NOT_EXISTS;

/**
 * 基於資料庫的 UReport2 {@link ReportProvider} 實現類
 *
 * 範本儲存在 report_ureport_file 表，按目前租戶隔離；範本名稱帶有 {@link #PREFIX} 字首，例如說 db:demo.ureport.xml
 *
 * 範本名稱的規範化（見 UReport2FileNameUtils）由 Service、範本快取各自完成，本類直接傳遞 UReport2 給出的原始名稱
 *
 * 注意：設計器載入儲存列表時，會把本物件序列化成 JSON，所以不要增加其它 getter 方法
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class UReport2DatabaseReportProvider implements ReportProvider {

    public static final String PREFIX = UReport2FileNameUtils.PREFIX;

    private static final String NAME = "資料庫";

    private final UReport2FileService ureport2FileService;
    private final UReport2ReportDefinitionCache reportDefinitionCache;

    @Override
    public InputStream loadReport(String file) {
        UReport2FileDO reportFile = ureport2FileService.getFileByName(UReport2FileNameUtils.removePrefix(file));
        if (reportFile == null) {
            throw exception(UREPORT2_FILE_NOT_EXISTS);
        }
        return new ByteArrayInputStream(reportFile.getContent().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void deleteReport(String file) {
        // 刪除範本，併發布新的版本號，讓所有例項的快取失效；本例項的快取，由 Service 在刪除時移除，與管理後台的刪除一致
        ureport2FileService.deleteFileByName(UReport2FileNameUtils.removePrefix(file));
    }

    @Override
    public List<ReportFile> getReportFiles() {
        return convertList(ureport2FileService.getFileList(),
                reportFile -> new ReportFile(reportFile.getName(), DateUtils.of(reportFile.getUpdateTime())));
    }

    @Override
    public void saveReport(String file, String content) {
        // 儲存範本，併發布新的版本號，讓所有例項的快取失效
        String version = ureport2FileService.saveFile(new UReport2FileSaveReqVO().setName(UReport2FileNameUtils.removePrefix(file)).setContent(content));
        // 設計器隨後會快取本次解析的範本定義，所以使用本次儲存釋出的版本號，不能重新讀取 Redis 中的最新版本號
        reportDefinitionCache.onFileSaved(file, version);
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public boolean disabled() {
        return false;
    }

    @Override
    public String getPrefix() {
        return PREFIX;
    }

}
