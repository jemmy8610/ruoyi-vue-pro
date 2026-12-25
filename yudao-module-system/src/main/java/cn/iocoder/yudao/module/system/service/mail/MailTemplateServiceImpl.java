package cn.iocoder.yudao.module.system.service.mail;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplatePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;
import cn.iocoder.yudao.module.system.dal.mysql.mail.MailTemplateMapper;
import cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants;
import com.google.common.annotations.VisibleForTesting;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.MAIL_TEMPLATE_CODE_EXISTS;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.MAIL_TEMPLATE_NOT_EXISTS;

/**
 * 信箱範本 Service 實現類
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
@Service
@Validated
@Slf4j
public class MailTemplateServiceImpl implements MailTemplateService {

    /**
     * 正規表示式，匹配 {} 中的變數
     */
    private static final Pattern PATTERN_PARAMS = Pattern.compile("\\{(.*?)}");

    /**
     * 正規表示式，判斷是否為完整的 HTML 檔案（包含 doctype、html、head 或 body 標籤）
     */
    private static final Pattern PATTERN_HTML_DOCUMENT = Pattern.compile("<(?:!doctype|html|head|body)[\\s/>]",
            Pattern.CASE_INSENSITIVE);

    @Resource
    private MailTemplateMapper mailTemplateMapper;

    @Override
    public Long createMailTemplate(MailTemplateSaveReqVO createReqVO) {
        // 驗證 code 是否唯一
        validateCodeUnique(null, createReqVO.getCode());

        // 插入
        MailTemplateDO template = BeanUtils.toBean(createReqVO, MailTemplateDO.class)
                .setParams(parseTemplateTitleAndContentParams(createReqVO.getTitle(), createReqVO.getContent()));
        mailTemplateMapper.insert(template);
        return template.getId();
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.MAIL_TEMPLATE,
            allEntries = true) // allEntries 清空所有快取，因為可能修改到 code 欄位，不好清理
    public void updateMailTemplate(@Valid MailTemplateSaveReqVO updateReqVO) {
        // 驗證是否存在
        validateMailTemplateExists(updateReqVO.getId());
        // 驗證 code 是否唯一
        validateCodeUnique(updateReqVO.getId(),updateReqVO.getCode());

        // 更新
        MailTemplateDO updateObj = BeanUtils.toBean(updateReqVO, MailTemplateDO.class)
                .setParams(parseTemplateTitleAndContentParams(updateReqVO.getTitle(), updateReqVO.getContent()));
        mailTemplateMapper.updateById(updateObj);
    }

    @VisibleForTesting
    void validateCodeUnique(Long id, String code) {
        MailTemplateDO template = mailTemplateMapper.selectByCode(code);
        if (template == null) {
            return;
        }
        // 存在 template 記錄的情況下
        if (id == null // 新增時，說明重複
                || ObjUtil.notEqual(id, template.getId())) { // 更新時，如果 id 不一致，說明重複
            // 傳入 code，否則訊息裡的 `{}` 會原樣展示給使用者（exception(ErrorCode) 單參過載不做格式化）
            throw exception(MAIL_TEMPLATE_CODE_EXISTS, code);
        }
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.MAIL_TEMPLATE,
            allEntries = true) // allEntries 清空所有快取，因為 id 不是直接的快取 code，不好清理
    public void deleteMailTemplate(Long id) {
        // 驗證是否存在
        validateMailTemplateExists(id);

        // 刪除
        mailTemplateMapper.deleteById(id);
    }

    @Override
    @CacheEvict(cacheNames = RedisKeyConstants.MAIL_TEMPLATE,
            allEntries = true) // allEntries 清空所有快取，因為 id 不是直接的快取 code，不好清理
    public void deleteMailTemplateList(List<Long> ids) {
        mailTemplateMapper.deleteByIds(ids);
    }

    private void validateMailTemplateExists(Long id) {
        if (mailTemplateMapper.selectById(id) == null) {
            throw exception(MAIL_TEMPLATE_NOT_EXISTS);
        }
    }

    @Override
    public MailTemplateDO getMailTemplate(Long id) {
        return mailTemplateMapper.selectById(id);
    }

    @Override
    @Cacheable(value = RedisKeyConstants.MAIL_TEMPLATE, key = "#code", unless = "#result == null")
    public MailTemplateDO getMailTemplateByCodeFromCache(String code) {
        return mailTemplateMapper.selectByCode(code);
    }

    @Override
    public PageResult<MailTemplateDO> getMailTemplatePage(MailTemplatePageReqVO pageReqVO) {
        return mailTemplateMapper.selectPage(pageReqVO);
    }

    @Override
    public List<MailTemplateDO> getMailTemplateList() {
        return mailTemplateMapper.selectList();
    }

    @Override
    public List<MailTemplateDO> getMailTemplateListByStatus(Integer status) {
        return mailTemplateMapper.selectListByStatus(status);
    }

    @Override
    public String formatMailTemplateContent(String content, Map<String, Object> params) {
        // 1. 先替換範本變數
        String formattedContent = StrUtil.format(content, params);

        if (StrUtil.isEmpty(formattedContent)) {
            return formattedContent;
        }

        // 關聯 Pull Request：https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/1461 討論
        // 2. 按標準 HTML 解析：完整檔案保留 doctype、head 等內容，片段只返回片段
        boolean fullDocument = PATTERN_HTML_DOCUMENT.matcher(formattedContent).find();
        Document document = fullDocument ? Jsoup.parse(formattedContent) : Jsoup.parseBodyFragment(formattedContent);
        document.outputSettings().prettyPrint(false);
        // 3. 將 pre 標籤替換為 div 標籤；pre 內只有一個 code 子節點時，同時去掉 code 的屬性
        for (Element pre : document.select("pre")) {
            if (pre.childNodeSize() == 1 && pre.childrenSize() == 1 && "code".equals(pre.child(0).normalName())) {
                pre.child(0).clearAttributes();
            }
            pre.tagName("div").clearAttributes();
        }
        return fullDocument ? document.outerHtml() : document.body().html();
    }

    @Override
    public long getMailTemplateCountByAccountId(Long accountId) {
        return mailTemplateMapper.selectCountByAccountId(accountId);
    }

    /**
     * 解析標題和內容中的引數
     */
    @VisibleForTesting
    public List<String> parseTemplateTitleAndContentParams(String title, String content) {
        List<String> titleParams = ReUtil.findAllGroup1(PATTERN_PARAMS, title);
        List<String> contentParams = ReUtil.findAllGroup1(PATTERN_PARAMS, content);
        // 合併引數並去重
        List<String> allParams = new ArrayList<>(titleParams);
        for (String param : contentParams) {
            if (!allParams.contains(param)) {
                allParams.add(param);
            }
        }
        return allParams;
    }

    /**
     * 獲得郵件範本中的引數，形如 {key}
     *
     * @param content 內容
     * @return 引數列表
     */
    List<String> parseTemplateContentParams(String content) {
        return ReUtil.findAllGroup1(PATTERN_PARAMS, content);
    }

}
