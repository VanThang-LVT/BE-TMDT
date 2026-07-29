package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.request.ReviewRequest;
import com.lvt.tmdt.dto.request.ReplyReviewRequest;
import com.lvt.tmdt.dto.response.ReviewResponse;
import com.lvt.tmdt.entity.*;
import com.lvt.tmdt.enums.ShopOrderStatus;
import com.lvt.tmdt.mapper.ReviewMapper;
import com.lvt.tmdt.repository.*;
import com.lvt.tmdt.service.intf.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReviewServiceImpl implements ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Override
    @Transactional
    public ReviewResponse createReview(Integer userId, ReviewRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        OrderItem orderItem = orderItemRepository.findById(request.getOrderItemId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sản phẩm trong đơn hàng"));

        if (!orderItem.getShopOrder().getOrder().getUser().getUserId().equals(userId)) {
            throw new IllegalArgumentException("Bạn không thể đánh giá sản phẩm của đơn hàng thuộc tài khoản khác");
        }
        if (orderItem.getShopOrder().getStatus() != ShopOrderStatus.COMPLETED) {
            throw new IllegalArgumentException("Bạn chỉ có thể đánh giá sau khi đơn hàng đã được giao thành công");
        }

        if (reviewRepository.existsByOrderItemOrderItemId(request.getOrderItemId())) {
            throw new IllegalArgumentException("Sản phẩm trong đơn hàng này đã được bạn đánh giá rồi");
        }

        byte[] data1 = null;
        byte[] data2 = null;
        try {
            if (request.getImage1() != null && !request.getImage1().isEmpty()) {
                data1 = request.getImage1().getBytes();
            }
            if (request.getImage2() != null && !request.getImage2().isEmpty()) {
                data2 = request.getImage2().getBytes();
            }
        } catch (Exception e) {
            throw new RuntimeException("Lỗi đọc file ảnh");
        }

        Review review = reviewMapper.mapToEntity(request, user, orderItem, data1, data2);

        review = reviewRepository.save(review);
        return reviewMapper.mapToResponse(review);
    }

    @Override
    public Page<ReviewResponse> getProductReviews(Integer productId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Review> reviews = reviewRepository.findByProductProductIdOrderByCreatedAtDesc(productId, pageable);
        return reviews.map(review -> reviewMapper.mapToResponse(review));
    }

    @Override
    public Page<ReviewResponse> getShopReviews(Integer sellerId, int page, int size) {
        Shop shop = shopRepository.findByUser_UserId(sellerId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cửa hàng của bạn"));

        Pageable pageable = PageRequest.of(page, size);
        Page<Review> reviews = reviewRepository.findByProduct_Shop_ShopIdOrderByCreatedAtDesc(shop.getShopId(), pageable);
        return reviews.map(review -> reviewMapper.mapToResponse(review));
    }

    @Override
    public boolean hasReviewed(Long orderItemId) {
        return reviewRepository.existsByOrderItemOrderItemId(orderItemId);
    }

    @Override
    public Map<String, Object> getProductReviewStats(Integer productId) {
        List<Review> reviews = reviewRepository.findByProductProductId(productId);
        Map<String, Object> stats = new HashMap<>();

        if (reviews.isEmpty()) {
            stats.put("averageRating", 0.0);
            stats.put("totalReviews", 0);
            Map<Integer, Integer> starCounts = new HashMap<>();
            for (int i = 1; i <= 5; i++) {
                starCounts.put(i, 0);
            }
            stats.put("starCounts", starCounts);
            return stats;
        }

        int total = reviews.size();
        double sum = 0.0;
        Map<Integer, Integer> starCounts = new HashMap<>();
        for (int i = 1; i <= 5; i++) {
            starCounts.put(i, 0);
        }

        for (Review r : reviews) {
            sum += r.getRating();
            starCounts.put(r.getRating(), starCounts.get(r.getRating()) + 1);
        }

        double average = Math.round((sum / total) * 10.0) / 10.0;

        stats.put("averageRating", average);
        stats.put("totalReviews", total);
        stats.put("starCounts", starCounts);

        return stats;
    }

    @Override
    @Transactional
    public ReviewResponse replyReview(Long reviewId, Integer sellerId, ReplyReviewRequest request) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đánh giá"));

        if (request.getReplyContent() == null || request.getReplyContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Nội dung phản hồi không được để trống");
        }
        if (request.getReplyContent().trim().length() < 5) {
            throw new IllegalArgumentException("Nội dung phản hồi quá ngắn, tối thiểu phải 5 ký tự");
        }
        if (request.getReplyContent().trim().length() > 500) {
            throw new IllegalArgumentException("Nội dung phản hồi không được vượt quá 500 ký tự");
        }

        if (!review.getProduct().getShop().getUser().getUserId().equals(sellerId)) {
            throw new IllegalArgumentException("Bạn không có quyền phản hồi đánh giá này");
        }

        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        ReviewReply reply = ReviewReply.builder()
                .review(review)
                .user(seller)
                .content(request.getReplyContent())
                .build();

        if (review.getReplies() == null) {
            review.setReplies(new java.util.ArrayList<>());
        } else if (!review.getReplies().isEmpty()) {
            throw new IllegalArgumentException("Bạn đã phản hồi đánh giá này rồi");
        }
        
        review.getReplies().add(reply);

        review = reviewRepository.save(review);
        return reviewMapper.mapToResponse(review);
    }

    @Override
    public ReviewResponse getReviewByOrderItemId(Long orderItemId) {
        Review review = reviewRepository.findByOrderItemOrderItemId(orderItemId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đánh giá cho sản phẩm này"));
        return reviewMapper.mapToResponse(review);
    }
}
