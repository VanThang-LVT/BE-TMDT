package com.lvt.tmdt.dto.response;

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
public class PaymentTransactionResponse {
    private Long transactionId;
    private Long paymentId;
    private Long orderId;
    private String customerName;
    private String customerEmail;
    private String paymentMethod;
    private BigDecimal amount;
    private String gatewayName;
    private String gatewayTransactionCode;
    private String transactionStatus;
    private LocalDateTime createdAt;
}
