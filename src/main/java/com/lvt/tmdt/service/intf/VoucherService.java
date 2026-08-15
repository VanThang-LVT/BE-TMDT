package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.request.VoucherRequest;
import com.lvt.tmdt.dto.response.VoucherResponse;
import com.lvt.tmdt.entity.Voucher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface VoucherService {

    Page<VoucherResponse> getAll(String keyword, Pageable pageable);
    VoucherResponse create(Integer adminId, VoucherRequest request);
    VoucherResponse update(Integer adminId, Integer voucherId, VoucherRequest request);
    void delete(Integer voucherId);
    Optional<Voucher> findBestVoucher(BigDecimal orderAmount, Integer userId);
    BigDecimal calculateDiscount(Voucher voucher, BigDecimal orderAmount);
    VoucherResponse previewBestVoucher(BigDecimal orderAmount, Integer userId);
    List<VoucherResponse> getAvailableVouchers(BigDecimal orderAmount, Integer userId);
    List<VoucherResponse> getUsedVouchers(Integer userId);

}
