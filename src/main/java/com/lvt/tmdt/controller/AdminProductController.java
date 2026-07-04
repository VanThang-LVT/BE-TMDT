package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.ApiResponse;
import com.lvt.tmdt.dto.response.ProductResponse;
import com.lvt.tmdt.service.intf.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {

    @Autowired
    private ProductService productService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ProductResponse>>> getAllProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ProductResponse> products = productService.getAllProductsForAdmin(keyword, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách sản phẩm thành công", products));
    }

    @PostMapping("/{productId}/approve")
    public ResponseEntity<?> approveProduct(@PathVariable Integer productId) {
        try {
            ProductResponse response = productService.approveProduct(productId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @PostMapping("/{productId}/reject")
    public ResponseEntity<?> rejectProduct(
            @PathVariable Integer productId,
            @RequestParam(required = false) String reason) {
        try {
            ProductResponse response = productService.rejectProduct(productId, reason);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @PostMapping("/sync-ai-search")
    public ResponseEntity<?> syncAllProductsToAI(@RequestParam(required = false) Integer fromProductId) {
        try {
            productService.syncAllProductsToAI(fromProductId);
            return ResponseEntity.ok().body("{\"message\": \"Quá trình đồng bộ dữ liệu AI đang chạy ngầm.\"}");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @PostMapping("/sync-ai-enrichment")
    public ResponseEntity<?> syncAndEnrichAllProductsToAI(@RequestParam(required = false) Integer fromProductId) {
        try {
            productService.syncAndEnrichAllProductsToAI(fromProductId);
            return ResponseEntity.ok().body("{\"message\": \"Quá trình càn quét AI Enrichment đang chạy ngầm.\"}");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }
}
