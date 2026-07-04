package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.response.PaymentTransactionResponse;
import org.springframework.data.domain.Page;

public interface PaymentService {
    Page<PaymentTransactionResponse> getAllTransactions(String keyword, String status, int page, int size);
}
