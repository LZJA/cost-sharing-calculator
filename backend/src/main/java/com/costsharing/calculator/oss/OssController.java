package com.costsharing.calculator.oss;

import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/oss")
@RequiredArgsConstructor
public class OssController {

    private final OssService ossService;

    public record PostPolicyRequest(
            @Size(max = 40) String folder,
            @Size(max = 200) String fileName,
            @Size(max = 80) String contentType
    ) {}

    public record DeleteObjectRequest(
            @NotBlank @Size(max = 600) String url
    ) {}

    @PostMapping("/post-policy")
    public ApiResponse<OssService.PostPolicyResponse> postPolicy(@Valid @RequestBody(required = false) PostPolicyRequest request) {
        String folder = request != null ? request.folder() : null;
        String fileName = request != null ? request.fileName() : null;
        String contentType = request != null ? request.contentType() : null;
        return ApiResponse.success(
                ossService.generatePostPolicy(CurrentAccount.id(), folder, fileName, contentType)
        );
    }

    @PostMapping("/delete")
    public ApiResponse<Boolean> deleteObject(@Valid @RequestBody DeleteObjectRequest request) {
        return ApiResponse.success(
                ossService.deleteOwnedObject(CurrentAccount.id(), request.url())
        );
    }
}
