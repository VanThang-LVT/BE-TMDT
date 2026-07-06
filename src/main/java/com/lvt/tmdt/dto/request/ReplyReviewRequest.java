package com.lvt.tmdt.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ReplyReviewRequest {
    @NotBlank(message = "Nội dung phản hồi không được để trống")
    private String replyContent;
}
