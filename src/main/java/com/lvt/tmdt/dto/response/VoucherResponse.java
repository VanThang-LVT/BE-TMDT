package com.lvt.tmdt.dto.response;

import com.lvt.tmdt.enums.DiscountType;
import com.lvt.tmdt.enums.VoucherStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoucherResponse {
    private Integer voucherId;
    private String voucherCode;
    private String voucherName;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal minOrderAmount;
    private BigDecimal maxDiscountAmount;
    private Integer quantity;
    private Integer usedQuantity;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private VoucherStatus status;
    private LocalDateTime createdAt;

    // Số tiền giảm thực tế khi áp dụng (chỉ trả về khi preview)
    private BigDecimal discountAmount;
    // Tổng tiền sau giảm
    private BigDecimal finalAmount;
}
