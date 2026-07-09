package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.ApiResponse;
import com.lvt.tmdt.dto.response.ShopOrderResponse;
import com.lvt.tmdt.enums.ShopOrderStatus;
import com.lvt.tmdt.service.intf.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ShopOrderResponse>>> getAllOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ShopOrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<ShopOrderResponse> response = orderService.getAllAdminOrders(keyword, status, pageable);
        
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách đơn hàng toàn sàn thành công", response));
    }

    @PostMapping("/{shopOrderId}/cancel")
    public ResponseEntity<ApiResponse<ShopOrderResponse>> adminCancelOrder(
            @PathVariable Long shopOrderId,
            @RequestBody(required = false) Map<String, String> payload) {
        
        String reason = "Admin huỷ đơn do vi phạm/tranh chấp";
        if (payload != null && payload.containsKey("cancelReason") && !payload.get("cancelReason").trim().isEmpty()) {
            reason = payload.get("cancelReason");
        }
        
        ShopOrderResponse response = orderService.adminCancelShopOrder(shopOrderId, reason);
        if (response.getWarningMessage() != null) {
            return ResponseEntity.ok(ApiResponse.success(response.getWarningMessage(), response));
        }
        return ResponseEntity.ok(ApiResponse.success("Admin huỷ đơn thành công", response));
    }
}
