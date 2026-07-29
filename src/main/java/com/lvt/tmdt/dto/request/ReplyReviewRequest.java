package com.lvt.tmdt.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReplyReviewRequest {
    @NotBlank(message = "Nội dung phản hồi không được để trống")
    @Size(min = 5, max = 500, message = "Nội dung phản hồi phải từ 5 đến 500 ký tự")
    private String replyContent;
}
