package com.lvt.tmdt.controller;

import com.lvt.tmdt.dto.request.ProductRequest;
import com.lvt.tmdt.dto.response.ProductResponse;
import com.lvt.tmdt.sercurity.CustomUserDetails;
import com.lvt.tmdt.service.intf.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/seller/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    @PostMapping(consumes = {"multipart/form-data"})
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ProductResponse> createProduct(
            @RequestPart("product") ProductRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ProductResponse response = productService.createProduct(request, userDetails.getUserId(), images);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<org.springframework.data.domain.Page<ProductResponse>> getMyProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        org.springframework.data.domain.Page<ProductResponse> responses = productService.getProductsBySeller(userDetails.getUserId(), keyword, page, size);
        return ResponseEntity.ok(responses);
    }

    @PutMapping(value = "/{productId}", consumes = {"multipart/form-data"})
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<?> updateProduct(
            @PathVariable Integer productId,
            @RequestPart("product") ProductRequest request,
            @RequestPart(value = "images", required = false) List<MultipartFile> images,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            ProductResponse response = productService.updateProduct(productId, request, userDetails.getUserId(), images);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @PatchMapping("/{productId}/stock")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<?> updateStock(
            @PathVariable Integer productId,
            @RequestParam(required = false) Long variantId,
            @RequestParam Integer stockQuantity,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            productService.updateStock(productId, variantId, stockQuantity, userDetails.getUserId());
            return ResponseEntity.ok().body("{\"message\": \"Cập nhật tồn kho thành công\"}");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @DeleteMapping("/{productId}")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<?> deleteProduct(
            @PathVariable Integer productId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            productService.deleteProduct(productId, userDetails.getUserId());
            return ResponseEntity.ok().body("{\"message\": \"Xóa sản phẩm thành công\"}");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("{\"message\": \"" + e.getMessage() + "\"}");
        }
    }

    @GetMapping("/top-selling")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<List<ProductResponse>> getMyTopSellingProducts(
            @RequestParam(defaultValue = "5") int limit,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<ProductResponse> responses = productService.getTopSellingProductsBySeller(userDetails.getUserId(), limit);
        return ResponseEntity.ok(responses);
    }
}
