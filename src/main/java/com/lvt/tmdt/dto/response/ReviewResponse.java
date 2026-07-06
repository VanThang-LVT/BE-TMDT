package com.lvt.tmdt.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewResponse {
    private Long reviewId;
    private Integer productId;
    private String productName;
    private String userFullName;
    private String userAvatarUrl;
    private Integer rating;
    private String content;
    private String imageUrl1;
    private String imageUrl2;
    private LocalDateTime createdAt;
    private String variantAttributes;
    private String sellerReply;
    private LocalDateTime repliedAt;
}
