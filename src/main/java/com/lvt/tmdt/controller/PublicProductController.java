package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.response.ProductResponse;
import com.lvt.tmdt.service.intf.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import com.lvt.tmdt.sercurity.CustomUserDetails;
import com.lvt.tmdt.dto.ApiResponse;
import org.springframework.data.domain.Page;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class PublicProductController {

    @Autowired
    private ProductService productService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ProductResponse>>> getActiveProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String prompt,
            @RequestParam(required = false) Short categoryId,
            @RequestParam(required = false) Integer shopId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ProductResponse> responses = productService.getAllActiveProducts(keyword, prompt, categoryId, shopId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách sản phẩm thành công", responses));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<?> getProductDetail(@PathVariable Integer productId) {
        try {
            ProductResponse response = productService.getProductById(productId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @PostMapping("/{productId}/view")
    public ResponseEntity<ApiResponse<Void>> trackProductView(
            @PathVariable Integer productId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            if (userDetails != null) {
                productService.trackProductView(productId, userDetails.getUserId());
            }
            return ResponseEntity.ok(ApiResponse.<Void>builder()
                    .success(true)
                    .message("Đã ghi nhận lượt xem")
                    .build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.<Void>builder()
                    .success(false)
                    .message(e.getMessage())
                    .build());
        }
    }

    @GetMapping("/recently-viewed")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getRecentlyViewedProducts(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            List<ProductResponse> products = productService.getRecentlyViewedProducts(userDetails.getUserId());
            return ResponseEntity.ok(ApiResponse.<List<ProductResponse>>builder()
                    .success(true)
                    .message("Lấy danh sách sản phẩm vừa xem thành công")
                    .data(products)
                    .build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.<List<ProductResponse>>builder()
                    .success(false)
                    .message(e.getMessage())
                    .build());
        }
    }

    @GetMapping("/top-selling")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getTopSellingProducts(
            @RequestParam(required = false) Integer shopId,
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<ProductResponse> products = (shopId != null) 
                    ? productService.getTopSellingProductsByShop(shopId, limit) 
                    : productService.getTopSellingProducts(limit);
            return ResponseEntity.ok(ApiResponse.<List<ProductResponse>>builder()
                    .success(true)
                    .message("Lấy danh sách sản phẩm bán chạy thành công")
                    .data(products)
                    .build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.<List<ProductResponse>>builder()
                    .success(false)
                    .message(e.getMessage())
                    .build());
        }
    }
}
