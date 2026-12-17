package com.warehouse.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class DocumentRequests {
    private DocumentRequests() {
    }

    public record ActionRequest(
            @NotBlank(message = "操作人不能为空")
            @Size(max = 50, message = "操作人不能超过 50 个字符")
            String operator
    ) {
    }

    public record CancelRequest(
            @NotBlank(message = "操作人不能为空")
            @Size(max = 50, message = "操作人不能超过 50 个字符")
            String operator,
            @Size(max = 500, message = "撤销原因不能超过 500 个字符")
            String reason
    ) {
    }
}
