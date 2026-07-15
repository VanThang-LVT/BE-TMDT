package com.lvt.tmdt.dto.request;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductRequest {
    private Short categoryId;
    private String productName;
    private String description;
    private BigDecimal price;
    private Integer stockQuantity;
    private String brand;
    private String keywords;
    private Map<Integer, String> attributes;
    private List<ProductVariantRequest> variants;
    private List<Integer> existingImageIdsToKeep;
    private Integer mainImageId;
}
