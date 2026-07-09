package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.Shop;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.ShopStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface ShopRepository extends JpaRepository<Shop, Integer> {
    List<Shop> findByStatus(ShopStatus status);
    Optional<Shop> findByUser(User user);
    Optional<Shop> findByUser_UserId(Integer userId);
    boolean existsByUser(User user);

    @Query("SELECT s FROM Shop s WHERE " +
           "(:keyword IS NULL OR LOWER(s.shopName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(s.user.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR s.status = :status)")
    Page<Shop> findShopsByKeywordAndStatus(
            @Param("keyword") String keyword, 
            @Param("status") ShopStatus status, 
            Pageable pageable);
}
