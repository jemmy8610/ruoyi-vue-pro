package cn.iocoder.yudao.module.infra.controller.admin.file.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "管理後台 - 檔案預簽名地址 Response VO")
@Data
public class FilePresignedUrlRespVO {

    @Schema(description = "配置編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "11")
    private Long configId;

    @Schema(description = "檔案上傳 URL", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "https://example.invalid/upload/example.png?signature=EXAMPLE")
    private String uploadUrl;

    /**
     * 為什麼要返回 url 欄位？
     *
     * 前端上傳完檔案後，需要使用該 URL 進行訪問
     */
    @Schema(description = "檔案訪問 URL", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "https://test.yudao.iocoder.cn/758d3a5387507358c7236de4c8f96de1c7f5097ff6a7722b34772fb7b76b140f.png")
    private String url;

    /**
     * 為什麼要返回 path 欄位？
     *
     * 前端上傳完檔案後，需要呼叫 createFile 記錄下 path 路徑
     */
    @Schema(description = "檔案路徑", requiredMode = Schema.RequiredMode.REQUIRED, example = "xxx.png")
    private String path;

}
