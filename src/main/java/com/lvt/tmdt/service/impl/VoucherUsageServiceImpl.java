package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.response.VoucherUsageResponse;
import com.lvt.tmdt.entity.VoucherUsage;
import com.lvt.tmdt.mapper.VoucherUsageMapper;
import com.lvt.tmdt.repository.VoucherUsageRepository;
import com.lvt.tmdt.service.intf.VoucherUsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoucherUsageServiceImpl implements VoucherUsageService {

    private final VoucherUsageRepository voucherUsageRepository;
    private final VoucherUsageMapper voucherUsageMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<VoucherUsageResponse> getVoucherUsages(Integer voucherId, Pageable pageable) {
        return voucherUsageRepository.findByVoucher_VoucherId(voucherId, pageable).map(voucherUsageMapper::mapToUsageResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VoucherUsageResponse> getAllVoucherUsages(String keyword, Pageable pageable) {
        Page<VoucherUsage> usagesPage;
        if (keyword != null && !keyword.trim().isEmpty()) {
            usagesPage = voucherUsageRepository.searchVoucherUsages(keyword.trim(), pageable);
        } else {
            usagesPage = voucherUsageRepository.findAll(pageable);
        }
        return usagesPage.map(voucherUsageMapper::mapToUsageResponse);
    }
}
