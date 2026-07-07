package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.response.VoucherUsageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface VoucherUsageService {
    Page<VoucherUsageResponse> getVoucherUsages(Integer voucherId, Pageable pageable);
    Page<VoucherUsageResponse> getAllVoucherUsages(String keyword, Pageable pageable);
}
