package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByOrderItemOrderItemId(Long orderItemId);
    Optional<Review> findByOrderItemOrderItemId(Long orderItemId);
    Page<Review> findByProductProductIdOrderByCreatedAtDesc(Integer productId, Pageable pageable);
    Page<Review> findByProduct_Shop_ShopIdOrderByCreatedAtDesc(Integer shopId, Pageable pageable);
    List<Review> findByProductProductId(Integer productId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.product.shop.shopId = :shopId")
    Double getAverageRatingByShopId(@Param("shopId") Integer shopId);
}
