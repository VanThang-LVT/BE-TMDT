package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.ApiResponse;
import com.lvt.tmdt.dto.response.PaymentTransactionResponse;
import com.lvt.tmdt.service.intf.PaymentService;
import com.lvt.tmdt.service.intf.OrderService;
import com.lvt.tmdt.dto.response.AdminReconciliationResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPaymentController {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrderService orderService;

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<Page<PaymentTransactionResponse>>> getAllTransactions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<PaymentTransactionResponse> transactions = paymentService.getAllTransactions(keyword, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách giao dịch thành công", transactions));
    }

    @GetMapping("/reconciliation")
    public ResponseEntity<ApiResponse<AdminReconciliationResponse>> getAdminReconciliation(
            @RequestParam(defaultValue = "month") String period) {
        AdminReconciliationResponse data = orderService.getAdminReconciliation(period);
        return ResponseEntity.ok(ApiResponse.success("Lấy dữ liệu đối soát tài chính thành công", data));
    }
}

