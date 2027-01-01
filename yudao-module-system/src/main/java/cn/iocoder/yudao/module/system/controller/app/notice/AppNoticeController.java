package cn.iocoder.yudao.module.system.controller.app.notice;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.system.controller.app.notice.vo.AppNoticeRespVO;
import cn.iocoder.yudao.module.system.dal.dataobject.notice.NoticeDO;
import cn.iocoder.yudao.module.system.service.notice.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

@Tag(name = "使用者 App - 通知公告")
@RestController
@RequestMapping("/system/notice")
@Validated
public class AppNoticeController {

    private static final int ACTIVE_NOTICE_LIMIT = 10;
    private static final Pattern BLOCK_TAG_PATTERN = Pattern.compile("(?i)<br\\s*/?>|</(?:p|div|li|h[1-6])>");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    @Resource
    private NoticeService noticeService;

    @GetMapping("/list")
    @Operation(summary = "取得啟用中的通知公告列表")
    @PermitAll
    public CommonResult<List<AppNoticeRespVO>> getActiveNoticeList() {
        List<NoticeDO> list = noticeService.getNoticeListByStatus(
                CommonStatusEnum.ENABLE.getStatus(), ACTIVE_NOTICE_LIMIT);
        return success(convertList(list, notice -> new AppNoticeRespVO(
                notice.getId(),
                StrUtil.trimToEmpty(notice.getTitle()),
                sanitizeContent(notice.getContent()),
                notice.getType())));
    }

    static String sanitizeContent(String content) {
        if (StrUtil.isBlank(content)) {
            return "";
        }
        String text = BLOCK_TAG_PATTERN.matcher(content).replaceAll(" ");
        text = HTML_TAG_PATTERN.matcher(text).replaceAll("");
        text = text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
        return WHITESPACE_PATTERN.matcher(text).replaceAll(" ").trim();
    }

}
