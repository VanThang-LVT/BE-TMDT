package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.request.ReviewRequest;
import com.lvt.tmdt.dto.response.ReviewResponse;
import org.springframework.data.domain.Page;

import java.util.Map;

public interface ReviewService {
    ReviewResponse createReview(Integer userId, ReviewRequest request);

    Page<ReviewResponse> getProductReviews(Integer productId, int page, int size);

    Page<ReviewResponse> getShopReviews(Integer sellerId, int page, int size);

    boolean hasReviewed(Long orderItemId);

    ReviewResponse replyReview(Long reviewId, Integer sellerId, com.lvt.tmdt.dto.request.ReplyReviewRequest request);

    ReviewResponse getReviewByOrderItemId(Long orderItemId);

    Map<String, Object> getProductReviewStats(Integer productId);
}
