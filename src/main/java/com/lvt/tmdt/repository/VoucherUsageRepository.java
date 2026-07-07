package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.VoucherUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface VoucherUsageRepository extends JpaRepository<VoucherUsage, Long> {
    Page<VoucherUsage> findByVoucher_VoucherId(Integer voucherId, Pageable pageable);

    @Query("SELECT vu FROM VoucherUsage vu WHERE " +
           "LOWER(vu.voucher.voucherCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(vu.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(vu.user.email) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<VoucherUsage> searchVoucherUsages(@Param("keyword") String keyword, Pageable pageable);
}
