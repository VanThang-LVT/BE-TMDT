package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.request.ProductRequest;
import com.lvt.tmdt.dto.response.ProductResponse;
import com.lvt.tmdt.enums.ShopStatus;
import com.lvt.tmdt.service.intf.AiModerationService;
import org.springframework.data.domain.*;
import com.lvt.tmdt.entity.Category;
import com.lvt.tmdt.entity.CategoryAttribute;
import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.entity.ProductImage;
import com.lvt.tmdt.entity.ProductAttributeValue;
import com.lvt.tmdt.entity.ProductApprovalHistory;
import com.lvt.tmdt.entity.ProductVariant;
import com.lvt.tmdt.entity.VariantAttribute;
import com.lvt.tmdt.dto.request.ProductVariantRequest;
import com.lvt.tmdt.entity.Shop;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.ApprovalStatus;
import com.lvt.tmdt.enums.ProductStatus;
import com.lvt.tmdt.repository.CategoryRepository;
import com.lvt.tmdt.repository.ProductRepository;
import com.lvt.tmdt.repository.ProductApprovalHistoryRepository;
import com.lvt.tmdt.repository.ShopRepository;
import com.lvt.tmdt.repository.UserRepository;
import com.lvt.tmdt.repository.ProductAttributeValueRepository;
import com.lvt.tmdt.repository.CategoryAttributeRepository;
import com.lvt.tmdt.repository.ProductImageRepository;
import com.lvt.tmdt.repository.UserProductViewRepository;
import com.lvt.tmdt.entity.UserProductView;
import com.lvt.tmdt.service.intf.ProductService;
import com.lvt.tmdt.service.intf.NotificationService;
import com.lvt.tmdt.service.intf.AISearchClientService;
import com.lvt.tmdt.event.ProductStockChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.lvt.tmdt.mapper.ProductMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;

import org.springframework.web.multipart.MultipartFile;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static java.util.concurrent.CompletableFuture.runAsync;

@Service
@Transactional
@Slf4j
public class ProductServiceImpl implements ProductService {

    private static final Executor AI_EXECUTOR = Executors.newFixedThreadPool(2);

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductApprovalHistoryRepository productApprovalHistoryRepository;

    @Autowired
    private ProductAttributeValueRepository productAttributeValueRepository;

    @Autowired
    private CategoryAttributeRepository categoryAttributeRepository;

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private UserProductViewRepository userProductViewRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AISearchClientService aiSearchClientService;

    @Autowired
    private AIEnrichmentService aiEnrichmentService;

    @Autowired
    private AiModerationService aiModerationService;

    @Override
    public ProductResponse createProduct(ProductRequest request, Integer userId, List<MultipartFile> images) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        Shop shop = shopRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cửa hàng của người dùng này"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy danh mục"));

        Product product = productMapper.mapToEntity(request, shop, category);

        if (images != null && !images.isEmpty()) {
            boolean isFirst = true;
            for (MultipartFile file : images) {
                if (file.isEmpty())
                    continue;
                ProductImage productImage = productMapper.mapToProductImage(file, product, isFirst);
                if (productImage != null) {
                    product.getImages().add(productImage);
                    isFirst = false;
                }
            }
        }

        Product saved = productRepository.save(product);

        final Product finalSaved = saved;
        if (request.getAttributes() != null && !request.getAttributes().isEmpty()) {
            for (Map.Entry<Integer, String> entry : request.getAttributes().entrySet()) {
                categoryAttributeRepository.findById(entry.getKey()).ifPresent(catAttr -> {
                    ProductAttributeValue val = productMapper.mapToProductAttributeValue(catAttr, entry.getValue(),
                            finalSaved);
                    if (val != null) {
                        productAttributeValueRepository.save(val);
                        finalSaved.getAttributeValues().add(val);
                    }
                });
            }
        }

        if (request.getVariants() != null && !request.getVariants().isEmpty()) {
            for (ProductVariantRequest vReq : request.getVariants()) {
                ProductVariant variant = new ProductVariant();
                variant.setProduct(saved);
                variant.setSku(vReq.getSku());
                variant.setPrice(vReq.getPrice() != null ? vReq.getPrice() : request.getPrice());
                variant.setStockQuantity(
                        vReq.getStockQuantity() != null ? vReq.getStockQuantity() : request.getStockQuantity());

                String imageUrl = vReq.getImageUrl();
                if (imageUrl != null && imageUrl.startsWith("data:image")) {
                    try {
                        String[] parts = imageUrl.split(",");
                        String base64Data = parts[1];

                        String contentType = "image/jpeg"; // default
                        try {
                            String metaPart = parts[0].split(";")[0]; // "data:image/png"
                            if (metaPart.contains(":")) {
                                contentType = metaPart.split(":")[1];
                            }
                        } catch (Exception ignored) {
                        }

                        byte[] decodedBytes = java.util.Base64.getMimeDecoder().decode(base64Data);

                        ProductImage pImage = new ProductImage();
                        pImage.setProduct(saved);
                        pImage.setImageData(decodedBytes);
                        pImage.setContentType(contentType);
                        pImage.setIsMain(false);
                        pImage = productImageRepository.save(pImage);
                        log.info("Saved variant image with ID: {}", pImage.getImageId());
                        saved.getImages().add(pImage);
                        variant.setImageUrl("/api/public/images/" + pImage.getImageId());
                    } catch (Exception e) {
                        log.error("FAILED TO SAVE VARIANT IMAGE", e);
                        variant.setImageUrl(null);
                    }
                } else {
                    variant.setImageUrl(imageUrl);
                }

                List<VariantAttribute> vAttrs = new ArrayList<>();
                if (vReq.getAttributes() != null) {
                    for (Map.Entry<Integer, String> entry : vReq.getAttributes().entrySet()) {
                        CategoryAttribute catAttr = categoryAttributeRepository.findById(entry.getKey()).orElse(null);
                        if (catAttr != null) {
                            VariantAttribute vAttr = new VariantAttribute();
                            vAttr.setVariant(variant);
                            vAttr.setCategoryAttribute(catAttr);
                            vAttr.setValueString(entry.getValue());
                            vAttrs.add(vAttr);
                        }
                    }
                }
                variant.setVariantAttributes(vAttrs);
                saved.getVariants().add(variant);
            }
            saved = productRepository.save(saved);
        }

        notificationService.sendToAllAdmins("Sản phẩm mới chờ duyệt",
                "Cửa hàng " + shop.getShopName() + " vừa đăng sản phẩm mới: " + saved.getProductName());

        //Embeding
        final Product finalProductForAI = saved;
        runAsync(() -> processProductAIEnrichment(finalProductForAI), AI_EXECUTOR);

        //Kiem duyet
        String fullText = generateFullTextForAI(saved, true);
        aiModerationService.moderateProductAsync(saved.getProductId(), fullText);

        return productMapper.mapToResponse(saved);
    }

    @Override
    public Page<ProductResponse> getProductsBySeller(Integer userId, String keyword, int page, int size) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        Shop shop = shopRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cửa hàng của người dùng này"));

        Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by("createdAt").descending());

        Page<Product> productPage = productRepository.searchBySeller(shop.getShopId(),
                keyword != null && !keyword.trim().isEmpty() ? keyword.trim() : null, pageable);

        return productPage.map(productMapper::mapToResponse);
    }

    @Override
    public ProductResponse updateProduct(Integer productId, ProductRequest request, Integer userId,
            List<MultipartFile> images) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        if (!product.getShop().getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Không có quyền sửa sản phẩm này");
        }

        ProductStatus initialStatus = product.getStatus();

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy danh mục"));
        productMapper.updateEntityFromRequest(request, product, category);

        if (initialStatus == ProductStatus.REJECTED || initialStatus == ProductStatus.ACTIVE) {
            product.setStatus(ProductStatus.PENDING);
        }

        List<Integer> variantImageIds = new ArrayList<>();
        for (ProductVariant v : product.getVariants()) {
            if (v.getImageUrl() != null && v.getImageUrl().startsWith("/api/public/images/")) {
                try {
                    String idStr = v.getImageUrl().substring("/api/public/images/".length());
                    variantImageIds.add(Integer.parseInt(idStr));
                } catch (Exception ignored) {
                }
            }
        }

        List<Integer> keepIds = request.getExistingImageIdsToKeep();
        if (keepIds == null) {
            keepIds = new ArrayList<>();
        }
        keepIds.addAll(variantImageIds);

        final List<Integer> finalKeepIds = keepIds;
        product.getImages().removeIf(img -> !finalKeepIds.contains(img.getImageId()));

        if (request.getMainImageId() != null) {
            for (ProductImage img : product.getImages()) {
                img.setIsMain(img.getImageId().equals(request.getMainImageId()));
            }
        } else {
            for (ProductImage img : product.getImages()) {
                img.setIsMain(false);
            }
        }

        if (images != null && !images.isEmpty() && images.stream().anyMatch(f -> !f.isEmpty())) {
            boolean isFirst = (request.getMainImageId() == null);
            for (MultipartFile file : images) {
                if (file.isEmpty())
                    continue;
                ProductImage productImage = productMapper.mapToProductImage(file, product, isFirst);
                if (productImage != null) {
                    product.getImages().add(productImage);
                    isFirst = false;
                }
            }
        }

        product.getAttributeValues().clear();
        if (request.getAttributes() != null && !request.getAttributes().isEmpty()) {
            for (Map.Entry<Integer, String> entry : request.getAttributes().entrySet()) {
                categoryAttributeRepository.findById(entry.getKey()).ifPresent(catAttr -> {
                    ProductAttributeValue val = productMapper.mapToProductAttributeValue(catAttr, entry.getValue(),
                            product);
                    if (val != null) {
                        product.getAttributeValues().add(val);
                    }
                });
            }
        }

        if (request.getVariants() != null && !request.getVariants().isEmpty()) {
            List<Long> requestedVariantIds = request.getVariants().stream()
                    .map(ProductVariantRequest::getVariantId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            product.getVariants()
                    .removeIf(v -> v.getVariantId() != null && !requestedVariantIds.contains(v.getVariantId()));

            for (ProductVariantRequest vReq : request.getVariants()) {
                ProductVariant variant = null;
                if (vReq.getVariantId() != null) {
                    variant = product.getVariants().stream()
                            .filter(v -> vReq.getVariantId().equals(v.getVariantId()))
                            .findFirst()
                            .orElse(null);
                }

                boolean isNew = false;
                if (variant == null) {
                    variant = new ProductVariant();
                    variant.setProduct(product);
                    variant.setVariantAttributes(new ArrayList<>());
                    isNew = true;
                }

                variant.setSku(vReq.getSku());
                if (vReq.getPrice() != null) {
                    variant.setPrice(vReq.getPrice());
                } else if (request.getPrice() != null) {
                    variant.setPrice(request.getPrice());
                }

                if (isNew) {
                    variant.setStockQuantity(
                            vReq.getStockQuantity() != null ? vReq.getStockQuantity() : request.getStockQuantity());
                }

                String imageUrl = vReq.getImageUrl();
                if (imageUrl != null && imageUrl.startsWith("data:image")) {
                    try {
                        String[] parts = imageUrl.split(",");
                        String base64Data = parts[1];

                        String contentType = "image/jpeg"; // default
                        try {
                            String metaPart = parts[0].split(";")[0]; // "data:image/png"
                            if (metaPart.contains(":")) {
                                contentType = metaPart.split(":")[1];
                            }
                        } catch (Exception ignored) {
                            log.debug("Could not parse content type from {}", parts[0]);
                        }

                        byte[] decodedBytes = java.util.Base64.getMimeDecoder().decode(base64Data);

                        ProductImage pImage = new ProductImage();
                        pImage.setProduct(product);
                        pImage.setImageData(decodedBytes);
                        pImage.setContentType(contentType);
                        pImage.setIsMain(false);
                        pImage = productImageRepository.save(pImage);
                        product.getImages().add(pImage);
                        variant.setImageUrl("/api/public/images/" + pImage.getImageId());
                    } catch (Exception e) {
                        variant.setImageUrl(null);
                    }
                } else {
                    variant.setImageUrl(imageUrl);
                }

                if (variant.getVariantAttributes() != null) {
                    variant.getVariantAttributes().clear();
                } else {
                    variant.setVariantAttributes(new ArrayList<>());
                }

                if (vReq.getAttributes() != null) {
                    for (Map.Entry<Integer, String> entry : vReq.getAttributes().entrySet()) {
                        CategoryAttribute catAttr = categoryAttributeRepository.findById(entry.getKey()).orElse(null);
                        if (catAttr != null) {
                            VariantAttribute vAttr = new VariantAttribute();
                            vAttr.setVariant(variant);
                            vAttr.setCategoryAttribute(catAttr);
                            vAttr.setValueString(entry.getValue());
                            variant.getVariantAttributes().add(vAttr);
                        }
                    }
                }

                if (isNew) {
                    product.getVariants().add(variant);
                }
            }
        }

        Product saved = productRepository.save(product);

        boolean transitionedToPending = (initialStatus != ProductStatus.PENDING
                && saved.getStatus() == ProductStatus.PENDING);
        if (transitionedToPending) {
            notificationService.sendToAllAdmins("Sản phẩm cập nhật chờ duyệt",
                    "Cửa hàng " + saved.getShop().getShopName() + " vừa cập nhật sản phẩm: " + saved.getProductName());
        }

        // Embeding
        final Product finalProductForAI = saved;
        runAsync(() -> processProductAIEnrichment(finalProductForAI), AI_EXECUTOR);

        // kiem duyet
        if (saved.getStatus() == ProductStatus.PENDING) {
            String fullText = generateFullTextForAI(saved, true);
            aiModerationService.moderateProductAsync(saved.getProductId(), fullText);
        }

        return productMapper.mapToResponse(saved);
    }

    @Override
    public void updateStock(Integer productId, Long variantId, Integer stockQuantity, Integer userId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        if (!product.getShop().getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Không có quyền cập nhật tồn kho sản phẩm này");
        }

        if (stockQuantity == null || stockQuantity < 0) {
            throw new RuntimeException("Số lượng tồn kho không hợp lệ");
        }

        if (variantId != null) {
            ProductVariant variant = product.getVariants().stream()
                    .filter(v -> v.getVariantId().equals(variantId))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy biến thể"));
            variant.setStockQuantity(stockQuantity);
            productRepository.save(product);
            eventPublisher.publishEvent(new ProductStockChangedEvent(this, product, variant, stockQuantity));
        } else {
            product.setStockQuantity(stockQuantity);
            productRepository.save(product);
            eventPublisher.publishEvent(new ProductStockChangedEvent(this, product, null, stockQuantity));
        }
    }

    @Override
    public void deleteProduct(Integer productId, Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        if (!product.getShop().getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Không có quyền xóa sản phẩm này");
        }

        if (product.getStatus() == ProductStatus.ACTIVE) {
            throw new RuntimeException("Không thể xóa sản phẩm đang bán. Vui lòng ẩn sản phẩm trước.");
        }

        product.setStatus(ProductStatus.DELETED);
        productRepository.save(product);
        aiSearchClientService.deleteProductVector(productId);
    }

    @Override
    public Page<ProductResponse> getAllProductsForAdmin(String keyword, String status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        ProductStatus productStatus = null;
        if (status != null && !status.trim().isEmpty()) {
            try {
                productStatus = ProductStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException e) {

            }
        }

        Page<Product> products = productRepository.searchProductsForAdmin(
                keyword != null && !keyword.trim().isEmpty() ? keyword.trim() : null,
                productStatus,
                pageable);
        return products.map(productMapper::mapToResponse);
    }

    @Override
    public ProductResponse approveProduct(Integer productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        if (product.getStatus() != ProductStatus.PENDING) {
            throw new RuntimeException("Chỉ có thể duyệt sản phẩm đang chờ duyệt");
        }

        product.setStatus(ProductStatus.ACTIVE);
        Product saved = productRepository.save(product);

        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User admin = userRepository.findByEmail(email).orElse(null);
        if (admin != null) {
            ProductApprovalHistory history = ProductApprovalHistory.builder()
                    .product(saved)
                    .admin(admin)
                    .status(ApprovalStatus.APPROVED)
                    .note("Được duyệt thành công")
                    .build();
            productApprovalHistoryRepository.save(history);
        }

        notificationService.createNotification(product.getShop().getUser(), "Sản phẩm được phê duyệt",
                "Sản phẩm '" + product.getProductName() + "' của bạn đã được hệ thống phê duyệt thành công.");
        return productMapper.mapToResponse(saved);
    }

    @Override
    public ProductResponse rejectProduct(Integer productId, String reason) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));

        if (product.getStatus() != ProductStatus.PENDING && product.getStatus() != ProductStatus.ACTIVE) {
            throw new RuntimeException("Chỉ có thể từ chối sản phẩm đang chờ duyệt hoặc đang hoạt động");
        }

        product.setStatus(ProductStatus.REJECTED);
        Product saved = productRepository.save(product);

        aiSearchClientService.deleteProductVector(productId);

        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User admin = userRepository.findByEmail(email).orElse(null);
        if (admin != null) {
            ProductApprovalHistory history = ProductApprovalHistory.builder()
                    .product(saved)
                    .admin(admin)
                    .status(ApprovalStatus.REJECTED)
                    .note(reason != null && !reason.trim().isEmpty() ? reason.trim() : "Từ chối/Khóa sản phẩm")
                    .build();
            productApprovalHistoryRepository.save(history);
        }

        String notifContent = "Sản phẩm '" + product.getProductName()
                + "' của bạn đã bị từ chối hoặc bị khóa do vi phạm chính sách.";
        if (reason != null && !reason.trim().isEmpty()) {
            notifContent += " Lý do: " + reason.trim();
        }

        notificationService.createNotification(product.getShop().getUser(), "Sản phẩm bị từ chối/khóa", notifContent);
        return productMapper.mapToResponse(saved);
    }

    @Override
    public Page<ProductResponse> getAllActiveProducts(String keyword, String prompt, Short categoryId, Integer shopId, int page, int size) {
        String searchQuery = (prompt != null && !prompt.trim().isEmpty()) ? prompt.trim()
                           : (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        List<Short> categoryIds = null;
        if (categoryId != null) {
            categoryIds = new ArrayList<>();
            categoryIds.add(categoryId);

            List<Category> allCategories = categoryRepository.findAll();
            Queue<Short> queue = new java.util.LinkedList<>();
            queue.add(categoryId);

            while (!queue.isEmpty()) {
                Short currentId = queue.poll();
                for (Category cat : allCategories) {
                    if (cat.getParentId() != null && cat.getParentId().equals(currentId)) {
                        if (!categoryIds.contains(cat.getCategoryId())) {
                            categoryIds.add(cat.getCategoryId());
                            queue.add(cat.getCategoryId());
                        }
                    }
                }
            }
        }
        Page<Product> productPage;

        //Tìm kiếm
        if (searchQuery != null) {
            int wordCount = searchQuery.trim().split("\\s+").length;
            if (wordCount > 4) {
                productPage = performAIVectorSearch(searchQuery, pageable);
            } else {
                productPage = executeSQLSearch(searchQuery, categoryIds, shopId, pageable);
            }
        } else {
            if (categoryIds != null) {
                productPage = productRepository.searchActiveProductsByCategoryIds(null, categoryIds, shopId, pageable);
            } else {
                productPage = productRepository.searchAllActiveProducts(null, shopId, pageable);
            }
        }
        return productPage.map(productMapper::mapToResponse);
    }

    private Page<Product> performAIVectorSearch(String query, Pageable pageable) {
        try {
            List<Integer> aiProductIds = aiSearchClientService.searchProductIds(query, 10, 1.0);
            if (aiProductIds != null && !aiProductIds.isEmpty()) {
                List<Product> dbProducts = productRepository.findAllById(aiProductIds);
                Map<Integer, Product> productMap = dbProducts.stream()
                        .collect(Collectors.toMap(Product::getProductId, p -> p));

                List<Product> products = new ArrayList<>();
                for (Integer id : aiProductIds) {
                    Product p = productMap.get(id);
                    if (p != null && p.getStatus() == ProductStatus.ACTIVE
                            && p.getShop().getStatus() == ShopStatus.ACTIVE) {
                        products.add(p);
                    }
                }
                if (!products.isEmpty()) {
                    int start = (int) pageable.getOffset();
                    int end = Math.min((start + pageable.getPageSize()), products.size());
                    List<Product> pageContent = (start <= products.size()) ? products.subList(start, end) : Collections.emptyList();
                    return new PageImpl<>(pageContent, pageable, products.size());
                }
            }
        } catch (Exception e) {
            log.error("Lỗi khi tìm kiếm AI Vector Search: {}", e.getMessage());
        }
        return new PageImpl<>(Collections.emptyList(), pageable, 0);
    }

    private Page<Product> executeSQLSearch(String query, List<Short> categoryIds, Integer shopId, Pageable pageable) {
        if (categoryIds != null) {
            return productRepository.searchActiveProductsByCategoryIds(query, categoryIds, shopId, pageable);
        } else {
            return productRepository.searchAllActiveProducts(query, shopId, pageable);
        }
    }

    @Override
    public ProductResponse getProductById(Integer productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
        if (product.getStatus() != ProductStatus.ACTIVE) {
            throw new RuntimeException("Sản phẩm không khả dụng");
        }
        return productMapper.mapToResponse(product);
    }

    @Override
    public void syncAllProductsToAI(Integer fromProductId) {
        List<Product> products = (fromProductId != null)
                ? productRepository.findFromProductId(fromProductId)
                : productRepository.findAll();
        int count = 0;
        for (Product product : products) {
            if (product.getStatus() != ProductStatus.DELETED && product.getStatus() != ProductStatus.REJECTED) {
                aiSearchClientService.vectorizeProduct(product.getProductId(), generateFullTextForAI(product, false));
                count++;
            }
        }
        log.info("Đã bắt đầu tiến trình đồng bộ {} sản phẩm (bắt đầu từ ID: {}) sang AI Service", count, fromProductId);
    }

    @Override
    @Async
    public void syncAndEnrichAllProductsToAI(Integer fromProductId) {
        List<Product> products = (fromProductId != null)
                ? productRepository.findFromProductId(fromProductId)
                : productRepository.findAll();
        int count = 0;
        log.info(
                "Bắt đầu tiến trình CÀN QUÉT VÀ LÀM GIÀU TỪ KHÓA (AI Enrichment) cho {} sản phẩm (bắt đầu từ ID: {})...",
                products.size(), fromProductId);

        for (Product product : products) {
            if (product.getStatus() != ProductStatus.DELETED && product.getStatus() != ProductStatus.REJECTED) {
                if (processProductAIEnrichment(product)) {
                    count++;
                }
            }
        }
        log.info("Hoàn tất càn quét và đồng bộ AI cho {} sản phẩm!", count);
    }

    private boolean processProductAIEnrichment(Product product) {
        try {
            String fullContext = generateFullTextForAI(product, true);
            String smartKeywords = aiEnrichmentService.generateRichKeywords(fullContext);
            String finalContextForVectorDB;
            if (smartKeywords != null && !smartKeywords.isEmpty()) {
                finalContextForVectorDB = smartKeywords;
            } else {
                finalContextForVectorDB = generateFullTextForAI(product, false);
            }

            aiSearchClientService.vectorizeProduct(product.getProductId(), finalContextForVectorDB);

            return true;
        } catch (Exception e) {
            log.error("Lỗi khi xử lý AI Enrichment cho sản phẩm ID {}: {}", product.getProductId(), e.getMessage());
            return false;
        }
    }

    private String generateFullTextForAI(Product product, boolean includeDescription) {
        StringBuilder sb = new StringBuilder();

        if (product.getProductName() != null) {
            sb.append(product.getProductName());
        }
        if (product.getBrand() != null && !product.getBrand().trim().isEmpty()) {
            sb.append(" (").append(product.getBrand()).append("). ");
        } else {
            sb.append(". ");
        }

        if (product.getCategory() != null && product.getCategory().getCategoryName() != null) {
            sb.append("Danh mục: ").append(product.getCategory().getCategoryName()).append(". ");
        }
        if (product.getKeywords() != null && !product.getKeywords().trim().isEmpty()) {
            sb.append("Đặc tính: ").append(product.getKeywords()).append(". ");
        }
        sb.append("Thông số: ");
        if (product.getAttributeValues() != null) {
            for (ProductAttributeValue attr : product.getAttributeValues()) {
                if (attr.getValueString() != null && !attr.getValueString().trim().isEmpty()) {
                    if (attr.getCategoryAttribute() != null) {
                        sb.append(attr.getCategoryAttribute().getAttrName()).append(" ");
                    }
                    sb.append(attr.getValueString()).append(", ");
                }
            }
        }
        if (product.getVariants() != null) {
            for (ProductVariant variant : product.getVariants()) {
                if (variant.getVariantAttributes() != null) {
                    for (VariantAttribute vAttr : variant.getVariantAttributes()) {
                        if (vAttr.getValueString() != null && !vAttr.getValueString().trim().isEmpty()) {
                            sb.append(vAttr.getValueString()).append(", ");
                        }
                    }
                }
            }
        }

        sb.append(". ");
        if (includeDescription && product.getDescription() != null) {
            String cleanDescription = product.getDescription().replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ")
                    .trim();
            if (cleanDescription.length() > 300) {
                cleanDescription = cleanDescription.substring(0, 300) + "...";
            }
            sb.append(cleanDescription);
        }
        return sb.toString().replaceAll(",\\s*\\.", ".").replaceAll("\\s+", " ").trim();
    }

    @Override
    public void trackProductView(Integer productId, Integer userId) {
        if (userId == null)
            return;
        userProductViewRepository.findFirstByUser_UserIdAndProduct_ProductId(userId, productId)
                .ifPresentOrElse(
                        view -> {
                            view.setViewedAt(java.time.LocalDateTime.now());
                            userProductViewRepository.save(view);
                        },
                        () -> {
                            User user = userRepository.findById(userId).orElse(null);
                            Product product = productRepository.findById(productId).orElse(null);
                            if (user != null && product != null) {
                                UserProductView newView = UserProductView.builder()
                                        .user(user)
                                        .product(product)
                                        .category(product.getCategory())
                                        .build();
                                userProductViewRepository.save(newView);
                            }
                        });
    }

    @Override
    public List<ProductResponse> getRecentlyViewedProducts(Integer userId) {
        if (userId == null)
            return new ArrayList<>();
        Pageable pageable = PageRequest.of(0, 30);
        Page<UserProductView> views = userProductViewRepository.findByUser_UserIdOrderByViewedAtDesc(userId, pageable);
        Set<Integer> seenProductIds = new HashSet<>();
        return views.stream()
                .filter(view -> seenProductIds.add(view.getProduct().getProductId()))
                .limit(10)
                .map(view -> productMapper.mapToResponse(view.getProduct()))
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductResponse> getTopSellingProducts(int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        Page<Product> products = productRepository.findTopSellingProducts(ProductStatus.ACTIVE, pageable);
        return products.stream()
                .map(productMapper::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductResponse> getTopSellingProductsByShop(Integer shopId, int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        Page<Product> products = productRepository.findTopSellingProductsByShop(shopId, ProductStatus.ACTIVE, pageable);
        return products.stream()
                .map(productMapper::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductResponse> getTopSellingProductsBySeller(Integer userId, int limit) {
        Shop shop = shopRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new RuntimeException("Shop không tồn tại"));
        Pageable pageable = PageRequest.of(0, limit);
        Page<Product> products = productRepository.findTopSellingProductsBySeller(shop.getShopId(), pageable);
        return products.stream()
                .map(productMapper::mapToResponse)
                .collect(Collectors.toList());
    }
}
