package cn.iocoder.yudao.module.infra.controller.app.file.vo;

import cn.iocoder.yudao.module.infra.controller.admin.file.vo.file.FileUploadReqVO;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Schema(description = "使用者 App - 上傳檔案 Request VO")
@Data
public class AppFileUploadReqVO {

    @Schema(description = "檔案附件", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "檔案附件不能為空")
    private MultipartFile file;

    @Schema(description = "檔案目錄", example = "XXX/YYY")
    private String directory;

    @AssertTrue(message = "檔案目錄不正確")
    @JsonIgnore
    public boolean isDirectoryValid() {
        return FileUploadReqVO.isDirectoryValid(directory);
    }

}
