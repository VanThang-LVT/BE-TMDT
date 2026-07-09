package com.lvt.tmdt.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminReconciliationResponse {
    private long totalOrders;
    private long completedOrders;
    private long pendingOrders;
    private long cancelledOrders;
    private BigDecimal totalRevenue;
    private BigDecimal totalCommission;
    private BigDecimal totalSellerPayout;
    private BigDecimal pendingSettlement;
    private BigDecimal totalVoucherDiscount;
    private BigDecimal netPlatformRevenue;
    private List<Map<String, Object>> shopDetails;
    private List<Map<String, Object>> monthlyDetails;
}
