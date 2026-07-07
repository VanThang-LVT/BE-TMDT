package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.response.VoucherUsageResponse;
import com.lvt.tmdt.entity.VoucherUsage;
import org.springframework.stereotype.Component;

@Component
public class VoucherUsageMapper {

    public VoucherUsageResponse mapToUsageResponse(VoucherUsage usage) {
        if (usage == null) return null;
        return VoucherUsageResponse.builder()
                .usageId(usage.getVoucherUsageId())
                .voucherId(usage.getVoucher().getVoucherId())
                .voucherCode(usage.getVoucher().getVoucherCode())
                .userId(usage.getUser().getUserId())
                .userEmail(usage.getUser().getEmail())
                .userFullName(usage.getUser().getFullName())
                .orderId(usage.getOrder().getOrderId())
                .orderTotalAmount(usage.getOrder().getTotalAmount().toString())
                .usedAt(usage.getUsedAt())
                .build();
    }
}
