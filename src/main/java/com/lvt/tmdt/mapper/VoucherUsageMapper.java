package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.response.VoucherUsageResponse;
import com.lvt.tmdt.entity.VoucherUsage;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class VoucherUsageMapper {

    public VoucherUsageResponse mapToUsageResponse(VoucherUsage usage) {
        if (usage == null) return null;
        BigDecimal totalAmount = usage.getOrder().getTotalAmount() != null ? usage.getOrder().getTotalAmount() : BigDecimal.ZERO;
        BigDecimal discountAmount = usage.getOrder().getDiscountAmount() != null ? usage.getOrder().getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal originalAmount = totalAmount.add(discountAmount);

        return VoucherUsageResponse.builder()
                .usageId(usage.getVoucherUsageId())
                .voucherId(usage.getVoucher().getVoucherId())
                .voucherCode(usage.getVoucher().getVoucherCode())
                .userId(usage.getUser().getUserId())
                .userEmail(usage.getUser().getEmail())
                .userFullName(usage.getUser().getFullName())
                .orderId(usage.getOrder().getOrderId())
                .orderOriginalAmount(originalAmount.toString())
                .orderDiscountAmount(discountAmount.toString())
                .orderTotalAmount(totalAmount.toString())
                .usedAt(usage.getUsedAt())
                .build();
    }
}
