package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.ApiResponse;
import com.lvt.tmdt.dto.request.VoucherRequest;
import com.lvt.tmdt.dto.response.VoucherResponse;
import com.lvt.tmdt.dto.response.VoucherUsageResponse;
import com.lvt.tmdt.sercurity.CustomUserDetails;
import com.lvt.tmdt.service.intf.VoucherService;
import com.lvt.tmdt.service.intf.VoucherUsageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService voucherService;
    private final VoucherUsageService voucherUsageService;

    @GetMapping("/api/admin/vouchers")
    public ResponseEntity<ApiResponse<Page<VoucherResponse>>> getAll(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<VoucherResponse> result = voucherService.getAll(
                keyword,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách voucher thành công", result));
    }

    @PostMapping("/api/admin/vouchers")
    public ResponseEntity<ApiResponse<VoucherResponse>> create(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody VoucherRequest request) {
        VoucherResponse response = voucherService.create(userDetails.getUserId(), request);
        return ResponseEntity.ok(ApiResponse.success("Tạo voucher thành công", response));
    }

    @PutMapping("/api/admin/vouchers/{id}")
    public ResponseEntity<ApiResponse<VoucherResponse>> update(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Integer id,
            @Valid @RequestBody VoucherRequest request) {
        VoucherResponse response = voucherService.update(userDetails.getUserId(), id, request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật voucher thành công", response));
    }

    @DeleteMapping("/api/admin/vouchers/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Integer id) {
        voucherService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa voucher thành công", null));
    }

    @GetMapping("/api/admin/vouchers/usages")
    public ResponseEntity<ApiResponse<Page<VoucherUsageResponse>>> getAllUsages(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<VoucherUsageResponse> result = voucherUsageService.getAllVoucherUsages(
                keyword,
                PageRequest.of(page, size, Sort.by("usedAt").descending()));
        return ResponseEntity.ok(ApiResponse.success("Lấy tất cả lịch sử sử dụng voucher thành công", result));
    }

    @GetMapping("/api/admin/vouchers/{id}/usages")
    public ResponseEntity<ApiResponse<Page<VoucherUsageResponse>>> getUsages(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<VoucherUsageResponse> result = voucherUsageService.getVoucherUsages(id,
                PageRequest.of(page, size, Sort.by("usedAt").descending()));
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách sử dụng voucher thành công", result));
    }

    @GetMapping("/api/vouchers/preview")
    public ResponseEntity<ApiResponse<VoucherResponse>> previewBestVoucher(
            @RequestParam BigDecimal orderAmount,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        Integer userId = userDetails != null ? userDetails.getUserId() : null;
        VoucherResponse response = voucherService.previewBestVoucher(orderAmount, userId);
        return ResponseEntity.ok(ApiResponse.success("Lấy voucher tốt nhất thành công", response));
    }

    @GetMapping("/api/vouchers/available")
    public ResponseEntity<ApiResponse<List<VoucherResponse>>> getAvailableVouchers(
            @RequestParam BigDecimal orderAmount,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        Integer userId = userDetails != null ? userDetails.getUserId() : null;
        List<VoucherResponse> response = voucherService.getAvailableVouchers(orderAmount, userId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách voucher hợp lệ thành công", response));
    }

    @GetMapping("/api/vouchers/used")
    public ResponseEntity<ApiResponse<List<VoucherResponse>>> getUsedVouchers(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        Integer userId = userDetails != null ? userDetails.getUserId() : null;
        List<VoucherResponse> response = voucherService.getUsedVouchers(userId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách voucher đã sử dụng thành công", response));
    }
}
