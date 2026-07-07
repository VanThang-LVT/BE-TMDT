package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.request.VoucherRequest;
import com.lvt.tmdt.dto.response.VoucherResponse;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.entity.Voucher;
import org.springframework.stereotype.Component;

@Component
public class VoucherMapper {

    public VoucherResponse mapToResponse(Voucher voucher) {
        if (voucher == null) return null;
        return VoucherResponse.builder()
                .voucherId(voucher.getVoucherId())
                .voucherCode(voucher.getVoucherCode())
                .voucherName(voucher.getVoucherName())
                .discountType(voucher.getDiscountType())
                .discountValue(voucher.getDiscountValue())
                .minOrderAmount(voucher.getMinOrderAmount())
                .maxDiscountAmount(voucher.getMaxDiscountAmount())
                .quantity(voucher.getQuantity())
                .usedQuantity(voucher.getUsedQuantity())
                .startDate(voucher.getStartDate())
                .endDate(voucher.getEndDate())
                .status(voucher.getStatus())
                .createdAt(voucher.getCreatedAt())
                .build();
    }



    public Voucher mapToEntity(VoucherRequest request, User admin) {
        if (request == null) return null;
        return Voucher.builder()
                .voucherCode(request.getVoucherCode() != null ? request.getVoucherCode().toUpperCase().trim() : null)
                .voucherName(request.getVoucherName())
                .discountType(request.getDiscountType())
                .discountValue(request.getDiscountValue())
                .minOrderAmount(request.getMinOrderAmount())
                .maxDiscountAmount(request.getMaxDiscountAmount())
                .quantity(request.getQuantity())
                .usedQuantity(0)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .status(request.getStatus())
                .createdBy(admin)
                .build();
    }

    public void updateEntityFromRequest(Voucher voucher, VoucherRequest request) {
        if (request == null || voucher == null) return;
        
        if (request.getVoucherCode() != null) {
            voucher.setVoucherCode(request.getVoucherCode().toUpperCase().trim());
        }
        voucher.setVoucherName(request.getVoucherName());
        voucher.setDiscountType(request.getDiscountType());
        voucher.setDiscountValue(request.getDiscountValue());
        voucher.setMinOrderAmount(request.getMinOrderAmount());
        voucher.setMaxDiscountAmount(request.getMaxDiscountAmount());
        voucher.setQuantity(request.getQuantity());
        voucher.setStartDate(request.getStartDate());
        voucher.setEndDate(request.getEndDate());
        if (request.getStatus() != null) {
            voucher.setStatus(request.getStatus());
        }
    }
}
