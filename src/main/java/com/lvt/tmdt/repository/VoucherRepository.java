package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.Voucher;
import com.lvt.tmdt.enums.VoucherStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface VoucherRepository extends JpaRepository<Voucher, Integer> {

    boolean existsByVoucherCode(String voucherCode);
    Page<Voucher> findByVoucherCodeContainingIgnoreCaseOrVoucherNameContainingIgnoreCase(String code, String name, Pageable pageable);
    @Query("""
        SELECT v FROM Voucher v
        WHERE v.status = 'ACTIVE'
          AND v.startDate <= :now
          AND v.endDate >= :now
          AND v.usedQuantity < v.quantity
          AND (v.minOrderAmount IS NULL OR v.minOrderAmount <= :orderAmount)
        ORDER BY
          CASE v.discountType
            WHEN 'PERCENTAGE' THEN v.discountValue
            ELSE 0
          END DESC,
          v.discountValue DESC
    """)
    List<Voucher> findApplicableVouchers(
            @Param("orderAmount") BigDecimal orderAmount,
            @Param("now") LocalDateTime now
    );
}
