package com.lvt.tmdt.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoucherUsageResponse {
    private Long usageId;
    private Integer voucherId;
    private String voucherCode;
    private Integer userId;
    private String userEmail;
    private String userFullName;
    private Long orderId;
    private String orderOriginalAmount;
    private String orderDiscountAmount;
    private String orderTotalAmount;
    private LocalDateTime usedAt;
}
