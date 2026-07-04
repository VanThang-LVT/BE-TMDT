package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.PaymentTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    @Query("SELECT pt FROM PaymentTransaction pt " +
           "JOIN pt.payment p " +
           "JOIN p.order o " +
           "JOIN o.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "   OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "   OR CAST(o.orderId AS string) LIKE CONCAT('%', :keyword, '%') " +
           "   OR LOWER(pt.gatewayTransactionCode) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR :status = '' OR pt.transactionStatus = :status)")
    Page<PaymentTransaction> searchTransactions(
            @Param("keyword") String keyword,
            @Param("status") String status,
            Pageable pageable);
}
