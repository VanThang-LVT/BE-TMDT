package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.response.PaymentTransactionResponse;
import com.lvt.tmdt.entity.PaymentTransaction;
import com.lvt.tmdt.mapper.PaymentMapper;
import com.lvt.tmdt.repository.PaymentTransactionRepository;
import com.lvt.tmdt.service.intf.PaymentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class PaymentServiceImpl implements PaymentService {

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private PaymentMapper paymentMapper;

    @Override
    public Page<PaymentTransactionResponse> getAllTransactions(String keyword, String status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<PaymentTransaction> transactions = paymentTransactionRepository.searchTransactions(keyword, status, pageable);
        
        return transactions.map(paymentMapper::mapToResponse);
    }
}
