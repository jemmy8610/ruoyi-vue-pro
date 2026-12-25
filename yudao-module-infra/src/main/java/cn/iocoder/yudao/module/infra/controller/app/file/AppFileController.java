package cn.iocoder.yudao.module.infra.controller.app.file;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
import cn.iocoder.yudao.module.infra.controller.app.file.vo.AppFileUploadReqVO;
import cn.iocoder.yudao.module.infra.service.file.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "使用者 App - 檔案儲存")
@RestController
@RequestMapping("/infra/file")
@Validated
@Slf4j
public class AppFileController {

    @Resource
    private FileService fileService;

    @PostMapping("/upload")
    @Operation(summary = "上傳檔案")
    @Parameter(name = "file", description = "檔案附件", required = true,
            schema = @Schema(type = "string", format = "binary"))
    public CommonResult<String> uploadFile(@Valid AppFileUploadReqVO uploadReqVO) throws Exception {
        MultipartFile file = uploadReqVO.getFile();
        // 邊讀邊寫到檔案儲存器，不把整個檔案讀入記憶體
        try (InputStream content = file.getInputStream()) {
            return success(fileService.createFile(content, file.getSize(), file.getOriginalFilename(),
                    uploadReqVO.getDirectory(), file.getContentType()));
        }
    }

    @GetMapping("/presigned-url")
    @Operation(summary = "取得檔案預簽名地址（上傳）", description = "模式二：前端上傳檔案：用於前端直接上傳七牛、阿里雲 OSS 等檔案儲存器")
    @Parameters({
            @Parameter(name = "name", description = "檔案名稱", required = true),
            @Parameter(name = "directory", description = "檔案目錄")
    })
    public CommonResult<FilePresignedUrlRespVO> getFilePresignedUrl(
            @RequestParam("name") String name,
            @RequestParam(value = "directory", required = false) String directory) {
        return success(fileService.presignPutUrl(name, directory));
    }

    @PostMapping("/create")
    @Operation(summary = "建立檔案", description = "模式二：前端上傳檔案：配合 presigned-url 介面，記錄上傳了上傳的檔案")
    public CommonResult<Long> createFile(@Valid @RequestBody FileCreateReqVO createReqVO) {
        return success(fileService.createFile(createReqVO));
    }

}
