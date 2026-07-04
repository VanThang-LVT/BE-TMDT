package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.response.PaymentTransactionResponse;
import com.lvt.tmdt.entity.PaymentTransaction;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentTransactionResponse mapToResponse(PaymentTransaction pt) {
        if (pt == null) {
            return null;
        }
        return PaymentTransactionResponse.builder()
                .transactionId(pt.getTransactionId())
                .paymentId(pt.getPayment().getPaymentId())
                .orderId(pt.getPayment().getOrder().getOrderId())
                .customerName(pt.getPayment().getOrder().getUser().getFullName())
                .customerEmail(pt.getPayment().getOrder().getUser().getEmail())
                .paymentMethod(pt.getPayment().getPaymentMethod())
                .amount(pt.getAmount())
                .gatewayName(pt.getGatewayName())
                .gatewayTransactionCode(pt.getGatewayTransactionCode())
                .transactionStatus(pt.getTransactionStatus())
                .createdAt(pt.getCreatedAt())
                .build();
    }
}
