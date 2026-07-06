package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.ApiResponse;
import com.lvt.tmdt.dto.request.ReplyReviewRequest;
import com.lvt.tmdt.dto.request.ReviewRequest;
import com.lvt.tmdt.dto.response.ReviewResponse;
import com.lvt.tmdt.sercurity.CustomUserDetails;
import com.lvt.tmdt.service.intf.ReviewService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ReviewResponse>> createReview(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @ModelAttribute ReviewRequest request) {
        ReviewResponse response = reviewService.createReview(userDetails.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Đánh giá sản phẩm thành công", response));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<ApiResponse<Page<ReviewResponse>>> getProductReviews(
            @PathVariable Integer productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ReviewResponse> response = reviewService.getProductReviews(productId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách đánh giá thành công", response));
    }

    @GetMapping("/product/{productId}/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getProductReviewStats(
            @PathVariable Integer productId) {
        Map<String, Object> response = reviewService.getProductReviewStats(productId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thống kê đánh giá thành công", response));
    }

    @GetMapping("/order-item/{orderItemId}/check")
    public ResponseEntity<ApiResponse<Boolean>> checkHasReviewed(
            @PathVariable Long orderItemId) {
        boolean hasReviewed = reviewService.hasReviewed(orderItemId);
        return ResponseEntity.ok(ApiResponse.success("Kiểm tra trạng thái đánh giá thành công", hasReviewed));
    }

    @GetMapping("/order-item/{orderItemId}")
    public ResponseEntity<ApiResponse<ReviewResponse>> getReviewByOrderItemId(
            @PathVariable Long orderItemId) {
        ReviewResponse response = reviewService.getReviewByOrderItemId(orderItemId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin đánh giá thành công", response));
    }

    @GetMapping("/shop")
    public ResponseEntity<ApiResponse<Page<ReviewResponse>>> getShopReviews(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ReviewResponse> response = reviewService.getShopReviews(userDetails.getUserId(), page, size);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách đánh giá của shop thành công", response));
    }

    @PostMapping("/{reviewId}/reply")
    public ResponseEntity<ApiResponse<ReviewResponse>> replyReview(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long reviewId,
            @Valid @RequestBody ReplyReviewRequest request) {
        ReviewResponse response = reviewService.replyReview(reviewId, userDetails.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Phản hồi đánh giá thành công", response));
    }
}
