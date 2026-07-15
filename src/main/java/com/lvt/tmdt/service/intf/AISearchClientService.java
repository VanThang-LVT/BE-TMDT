package com.lvt.tmdt.service.intf;

import java.util.List;

public interface AISearchClientService {
    void vectorizeProduct(Integer productId, String textContent);
    void deleteProductVector(Integer productId);
    List<Integer> searchProductIds(String query, int limit, double threshold);
}
