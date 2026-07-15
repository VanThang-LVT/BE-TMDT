package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.service.intf.AISearchClientService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AISearchClientServiceImpl implements AISearchClientService {

    private final String AI_SERVICE_URL = "http://127.0.0.1:8000/api";
    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    @Async
    public void vectorizeProduct(Integer productId, String textContent) {
        try {
            String url = AI_SERVICE_URL + "/vectorize";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> body = new HashMap<>();
            body.put("product_id", productId);
            body.put("text", textContent);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(url, request, String.class);

            log.info("Đã gửi thành công sản phẩm ID {} sang AI Vector Database", productId);
        } catch (Exception e) {
            log.error("Lỗi khi gửi sản phẩm ID {} sang AI Vector Database: {}", productId, e.getMessage());
        }
    }

    @Override
    @Async
    public void deleteProductVector(Integer productId) {
        try {
            String url = AI_SERVICE_URL + "/vectorize/" + productId;
            restTemplate.delete(url);
            log.info("Đã gửi yêu cầu xóa vector sản phẩm ID {} sang AI Service", productId);
        } catch (Exception e) {
            log.error("Lỗi khi gửi yêu cầu xóa vector sản phẩm ID {}: {}", productId, e.getMessage());
        }
    }

    @Override
    public List<Integer> searchProductIds(String query, int limit, double threshold) {
        try {
            String url = AI_SERVICE_URL + "/search";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> body = new HashMap<>();
            body.put("query", query);
            body.put("limit", limit);
            body.put("threshold", threshold); // Cosine distance: < threshold mới giữ lại

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);

            if (response != null && response.containsKey("results")) {
                List<Map<String, Object>> results = (List<Map<String, Object>>) response.get("results");

                if (!results.isEmpty()) {
                    double bestDist  = ((Number) results.get(0).get("distance")).doubleValue();
                    double worstDist = ((Number) results.get(results.size() - 1).get("distance")).doubleValue();
                    log.info("AI Search: {} kết quả (distance tốt nhất={}, xấu nhất={}, threshold={})",
                            results.size(), String.format("%.3f", bestDist),
                            String.format("%.3f", worstDist), threshold);
                } else {
                    log.info("AI Search: 0 kết quả với threshold={}", threshold);
                }

                return results.stream()
                        .map(r -> ((Number) r.get("product_id")).intValue())
                        .collect(Collectors.toList());
            }
        } catch (Exception e) {
            log.error("Lỗi khi tìm kiếm từ AI Service: {}", e.getMessage());
        }
        return List.of();
    }
}
