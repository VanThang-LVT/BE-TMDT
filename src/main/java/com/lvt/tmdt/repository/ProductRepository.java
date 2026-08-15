package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.enums.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface ProductRepository extends JpaRepository<Product, Integer> {
    List<Product> findByShop_ShopId(Integer shopId);
    Integer countByShop_ShopId(Integer shopId);
    
    @Query("SELECT p " +
            "FROM Product p " +
            "WHERE p.shop.shopId = :shopId AND p.status != 'DELETED' " +
            "AND (:keyword IS NULL OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.keywords) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.category.categoryName) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Product> searchBySeller(@Param("shopId") Integer shopId, @Param("keyword") String keyword, Pageable pageable);


    @Query("SELECT p " +
            "FROM Product p " +
            "WHERE p.status != 'DELETED' " +
            "AND (:status IS NULL OR p.status = :status) " +
            "AND (:keyword IS NULL " +
            "     OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(p.shop.shopName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(p.keywords) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(p.category.categoryName) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Product> searchProductsForAdmin(
            @Param("keyword") String keyword,
            @Param("status") ProductStatus status,
            Pageable pageable);

    @Query("SELECT p " +
            "FROM Product p " +
            "WHERE p.status = 'ACTIVE' AND p.shop.status = 'ACTIVE' " +
            "AND (:shopId IS NULL OR p.shop.shopId = :shopId) " +
            "AND p.category.categoryId IN :categoryIds " +
            "AND (:keyword IS NULL OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.keywords) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.category.categoryName) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Product> searchActiveProductsByCategoryIds(@Param("keyword") String keyword, @Param("categoryIds") List<Short> categoryIds, @Param("shopId") Integer shopId, Pageable pageable);

    @Query("SELECT p " +
            "FROM Product p " +
            "WHERE p.status = 'ACTIVE' AND p.shop.status = 'ACTIVE' " +
            "AND (:shopId IS NULL OR p.shop.shopId = :shopId) " +
            "AND (:keyword IS NULL OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.keywords) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(p.category.categoryName) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Product> searchAllActiveProducts(@Param("keyword") String keyword, @Param("shopId") Integer shopId, Pageable pageable);

    @Query("SELECT p FROM Product p WHERE p.productId >= :fromProductId")
    List<Product> findFromProductId(@Param("fromProductId") Integer fromProductId);

    @Query("SELECT p FROM Product p " +
           "LEFT JOIN OrderItem oi ON oi.product = p " +
           "LEFT JOIN oi.shopOrder so " +
           "LEFT JOIN so.order o " +
           "WHERE p.status = :status AND p.shop.status = 'ACTIVE' " +
           "GROUP BY p " +
           "ORDER BY COALESCE(SUM(CASE WHEN o.orderStatus <> 'CANCELLED' THEN oi.quantity ELSE 0 END), 0) DESC")
    Page<Product> findTopSellingProducts(@Param("status") ProductStatus status, Pageable pageable);

    @Query("SELECT p FROM Product p " +
           "LEFT JOIN OrderItem oi ON oi.product = p " +
           "LEFT JOIN oi.shopOrder so " +
           "LEFT JOIN so.order o " +
           "WHERE p.shop.shopId = :shopId AND p.status = :status AND p.shop.status = 'ACTIVE' " +
           "GROUP BY p " +
           "ORDER BY COALESCE(SUM(CASE WHEN o.orderStatus <> 'CANCELLED' THEN oi.quantity ELSE 0 END), 0) DESC")
    Page<Product> findTopSellingProductsByShop(@Param("shopId") Integer shopId, @Param("status") ProductStatus status, Pageable pageable);

    @Query("SELECT p FROM Product p " +
           "LEFT JOIN OrderItem oi ON oi.product = p " +
           "LEFT JOIN oi.shopOrder so " +
           "LEFT JOIN so.order o " +
           "WHERE p.shop.shopId = :shopId AND p.status != 'DELETED' " +
           "GROUP BY p " +
           "ORDER BY COALESCE(SUM(CASE WHEN o.orderStatus <> 'CANCELLED' THEN oi.quantity ELSE 0 END), 0) DESC")
    Page<Product> findTopSellingProductsBySeller(@Param("shopId") Integer shopId, Pageable pageable);
}
