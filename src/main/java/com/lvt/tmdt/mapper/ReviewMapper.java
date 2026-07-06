package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.request.ReviewRequest;
import com.lvt.tmdt.dto.response.ReviewResponse;
import com.lvt.tmdt.entity.OrderItem;
import com.lvt.tmdt.entity.ProductVariant;
import com.lvt.tmdt.entity.Review;
import com.lvt.tmdt.entity.User;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Component
public class ReviewMapper {

    public ReviewResponse mapToResponse(Review review) {
        if (review == null) {
            return null;
        }

        String variantAttributes = null;
        if (review.getOrderItem() != null && review.getOrderItem().getVariant() != null) {
            ProductVariant variant = review.getOrderItem().getVariant();
            if (variant.getVariantAttributes() != null) {
                variantAttributes = variant.getVariantAttributes().stream()
                        .map(attr -> attr.getCategoryAttribute().getAttrName() + ": " + attr.getValueString())
                        .collect(Collectors.joining(", "));
            }
        }

        String sellerReply = null;
        LocalDateTime repliedAt = null;

        if (review.getReplies() != null && !review.getReplies().isEmpty()) {
            com.lvt.tmdt.entity.ReviewReply reply = review.getReplies().get(0);
            sellerReply = reply.getContent();
            repliedAt = reply.getCreatedAt();
        }

        return ReviewResponse.builder()
                .reviewId(review.getReviewId())
                .productId(review.getProduct() != null ? review.getProduct().getProductId() : null)
                .productName(review.getProduct() != null ? review.getProduct().getProductName() : null)
                .userFullName(review.getUser().getFullName())
                .userAvatarUrl(review.getUser().getAvatarUrl())
                .rating(review.getRating())
                .content(review.getContent())
                .imageUrl1(review.getImageData1() != null ? "/api/public/images/review/" + review.getReviewId() + "/1"
                        : null)
                .imageUrl2(review.getImageData2() != null ? "/api/public/images/review/" + review.getReviewId() + "/2"
                        : null)
                .createdAt(review.getCreatedAt())
                .variantAttributes(variantAttributes)
                .sellerReply(sellerReply)
                .repliedAt(repliedAt)
                .build();
    }

    public Review mapToEntity(ReviewRequest request, User user, OrderItem orderItem, byte[] data1, byte[] data2) {
        if (request == null || user == null || orderItem == null) {
            return null;
        }

        return Review.builder()
                .user(user)
                .product(orderItem.getProduct())
                .orderItem(orderItem)
                .rating(request.getRating())
                .content(request.getContent())
                .imageData1(data1)
                .imageData2(data2)
                .build();
    }
}
