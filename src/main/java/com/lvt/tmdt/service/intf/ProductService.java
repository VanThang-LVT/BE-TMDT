package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.request.ProductRequest;
import com.lvt.tmdt.dto.response.ProductResponse;
import org.springframework.data.domain.Page;

import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface ProductService {
    ProductResponse createProduct(ProductRequest request, Integer userId, List<MultipartFile> images);
    Page<ProductResponse> getProductsBySeller(Integer userId, String keyword, int page, int size);
    ProductResponse updateProduct(Integer productId, ProductRequest request, Integer userId, List<MultipartFile> images);
    void updateStock(Integer productId, Long variantId, Integer stockQuantity, Integer userId);
    void deleteProduct(Integer productId, Integer userId);
    Page<ProductResponse> getAllProductsForAdmin(String keyword, String status, int page, int size);
    ProductResponse approveProduct(Integer productId);
    ProductResponse rejectProduct(Integer productId, String reason);
    Page<ProductResponse> getAllActiveProducts(String keyword, String prompt, Short categoryId, Integer shopId, int page, int size);
    ProductResponse getProductById(Integer productId);
    void syncAllProductsToAI(Integer fromProductId);
    void syncAndEnrichAllProductsToAI(Integer fromProductId);
    void trackProductView(Integer productId, Integer userId);
    List<ProductResponse> getRecentlyViewedProducts(Integer userId);
    List<ProductResponse> getTopSellingProducts(int limit);
    List<ProductResponse> getTopSellingProductsByShop(Integer shopId, int limit);
    List<ProductResponse> getTopSellingProductsBySeller(Integer userId, int limit);
}
