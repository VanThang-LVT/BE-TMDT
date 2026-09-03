package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.ShopOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import com.lvt.tmdt.enums.ShopOrderStatus;

@Repository
public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {

    @Query("SELECT so FROM ShopOrder so WHERE so.shop.shopId = :shopId " +
            "AND so.status != 'UNPAID' " +
            "AND (:statuses IS NULL OR so.status IN :statuses) " +
            "AND (:keyword IS NULL OR :keyword = '' OR LOWER(so.order.receiverName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR so.order.receiverPhone LIKE CONCAT('%', :keyword, '%') " +
            "OR CAST(so.shopOrderId AS string) LIKE CONCAT('%', :keyword, '%')) " +
            "AND (CAST(:startDate AS timestamp) IS NULL OR so.createdAt >= :startDate) " +
            "AND (CAST(:endDate AS timestamp) IS NULL OR so.createdAt <= :endDate)")
    Page<ShopOrder> findSellerOrdersFiltered(
            @Param("shopId") Integer shopId,
            @Param("keyword") String keyword,
            @Param("statuses") List<ShopOrderStatus> statuses,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,

            Pageable pageable);

    @Query("SELECT so FROM ShopOrder so WHERE so.status != 'UNPAID' " +
            "AND (:status IS NULL OR so.status = :status) " +
            "AND (:keyword IS NULL OR :keyword = '' " +
            "OR LOWER(so.order.receiverName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR so.order.receiverPhone LIKE CONCAT('%', :keyword, '%') " +
            "OR LOWER(so.shop.shopName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR CAST(so.shopOrderId AS string) LIKE CONCAT('%', :keyword, '%')) ")
    Page<ShopOrder> findAdminOrdersFiltered(
            @Param("keyword") String keyword,
            @Param("status") ShopOrderStatus status,
            Pageable pageable);

    @Query("SELECT so.status, COUNT(so) FROM ShopOrder so WHERE so.shop.shopId = :shopId AND so.status != 'UNPAID' GROUP BY so.status")
    List<Object[]> countOrdersByStatus(@Param("shopId") Integer shopId);


    @Query("SELECT so.status, COUNT(so), " +
           "COALESCE(SUM(so.subtotalAmount), 0), " +
           "COALESCE(SUM(so.commissionAmount), 0), " +
           "COALESCE(SUM(so.sellerAmount), 0) " +
           "FROM ShopOrder so WHERE so.status != 'UNPAID' " +
           "AND so.createdAt >= :start AND so.createdAt <= :end " +
           "GROUP BY so.status")
    List<Object[]> getAdminReconciliationSummary(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT so.shop.shopId, so.shop.shopName, COUNT(so), " +
           "SUM(CASE WHEN so.status = 'COMPLETED' THEN 1 ELSE 0 END), " +
           "COALESCE(SUM(CASE WHEN so.status = 'COMPLETED' THEN so.subtotalAmount ELSE 0 END), 0), " +
           "COALESCE(SUM(CASE WHEN so.status = 'COMPLETED' THEN so.commissionAmount ELSE 0 END), 0), " +
           "COALESCE(SUM(CASE WHEN so.status = 'COMPLETED' THEN so.sellerAmount ELSE 0 END), 0), " +
           "COALESCE(SUM(CASE WHEN so.status NOT IN ('COMPLETED', 'CANCELLED', 'UNPAID') THEN so.sellerAmount ELSE 0 END), 0) " +
           "FROM ShopOrder so WHERE so.status != 'UNPAID' " +
           "AND so.createdAt >= :start AND so.createdAt <= :end " +
           "GROUP BY so.shop.shopId, so.shop.shopName " +
           "ORDER BY SUM(CASE WHEN so.status = 'COMPLETED' THEN so.subtotalAmount ELSE 0 END) DESC")
    List<Object[]> getAdminReconciliationByShop(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT WEEKDAY(created_at) as wd, COUNT(*), " +
           "COALESCE(SUM(subtotal_amount), 0), " +
           "COALESCE(SUM(commission_amount), 0), " +
           "COALESCE(SUM(seller_amount), 0) " +
           "FROM shop_orders " +
           "WHERE status = 'COMPLETED' AND created_at >= :start AND created_at <= :end " +
           "GROUP BY WEEKDAY(created_at) " +
           "ORDER BY wd ASC",
           nativeQuery = true)
    List<Object[]> getAdminWeeklyReconciliation(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT DAY(created_at) as dy, COUNT(*), " +
           "COALESCE(SUM(subtotal_amount), 0), " +
           "COALESCE(SUM(commission_amount), 0), " +
           "COALESCE(SUM(seller_amount), 0) " +
           "FROM shop_orders " +
           "WHERE status = 'COMPLETED' AND created_at >= :start AND created_at <= :end " +
           "GROUP BY DAY(created_at) " +
           "ORDER BY dy ASC",
           nativeQuery = true)
    List<Object[]> getAdminMonthlyReconciliation(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT MONTH(created_at) as mo, COUNT(*), " +
           "COALESCE(SUM(subtotal_amount), 0), " +
           "COALESCE(SUM(commission_amount), 0), " +
           "COALESCE(SUM(seller_amount), 0) " +
           "FROM shop_orders " +
           "WHERE status = 'COMPLETED' AND created_at >= :start AND created_at <= :end " +
           "GROUP BY MONTH(created_at) " +
           "ORDER BY mo ASC",
           nativeQuery = true)
    List<Object[]> getAdminYearlyReconciliation(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT so.status, COUNT(so), " +
           "COALESCE(SUM(so.subtotalAmount), 0), " +
           "COALESCE(SUM(so.commissionAmount), 0), " +
           "COALESCE(SUM(so.sellerAmount), 0) " +
           "FROM ShopOrder so WHERE so.shop.shopId = :shopId AND so.status != 'UNPAID' " +
           "AND so.createdAt >= :start AND so.createdAt <= :end " +
           "GROUP BY so.status")
    List<Object[]> getSellerReconciliationSummary(@Param("shopId") Integer shopId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT DAY(so.created_at) as dy, COUNT(*), " +
           "COALESCE(SUM(so.subtotal_amount), 0), " +
           "COALESCE(SUM(so.commission_amount), 0), " +
           "COALESCE(SUM(so.seller_amount), 0) " +
           "FROM shop_orders so " +
           "WHERE so.shop_id = :shopId AND so.status = 'COMPLETED' AND so.created_at >= :start AND so.created_at <= :end " +
           "GROUP BY DAY(so.created_at) " +
           "ORDER BY dy ASC",
           nativeQuery = true)
    List<Object[]> getSellerMonthlyReconciliation(@Param("shopId") Integer shopId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT WEEKDAY(so.created_at) as wd, COUNT(*), " +
           "COALESCE(SUM(so.subtotal_amount), 0), " +
           "COALESCE(SUM(so.commission_amount), 0), " +
           "COALESCE(SUM(so.seller_amount), 0) " +
           "FROM shop_orders so " +
           "WHERE so.shop_id = :shopId AND so.status = 'COMPLETED' AND so.created_at >= :start AND so.created_at <= :end " +
           "GROUP BY WEEKDAY(so.created_at) " +
           "ORDER BY wd ASC",
           nativeQuery = true)
    List<Object[]> getSellerWeeklyReconciliation(@Param("shopId") Integer shopId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "SELECT MONTH(so.created_at) as mo, COUNT(*), " +
           "COALESCE(SUM(so.subtotal_amount), 0), " +
           "COALESCE(SUM(so.commission_amount), 0), " +
           "COALESCE(SUM(so.seller_amount), 0) " +
           "FROM shop_orders so " +
           "WHERE so.shop_id = :shopId AND so.status = 'COMPLETED' AND so.created_at >= :start AND so.created_at <= :end " +
           "GROUP BY MONTH(so.created_at) " +
           "ORDER BY mo ASC",
           nativeQuery = true)
    List<Object[]> getSellerYearlyReconciliation(@Param("shopId") Integer shopId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT so FROM ShopOrder so WHERE so.shop.shopId = :shopId AND so.status != 'UNPAID' " +
           "AND so.createdAt >= :start AND so.createdAt <= :end " +
           "ORDER BY so.createdAt DESC")
    List<ShopOrder> getSellerReconciliationOrders(@Param("shopId") Integer shopId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
