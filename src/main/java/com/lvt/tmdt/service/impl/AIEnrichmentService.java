package com.lvt.tmdt.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class AIEnrichmentService {


    private final String OLLAMA_URL = "http://localhost:11434/api/generate";

    public String generateRichKeywords(String fullProductText) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(600000);
        RestTemplate restTemplate = new RestTemplate(factory);
        ObjectMapper mapper = new ObjectMapper();

        String prompt = String.format("""
                Bạn là AI chuyên tạo dữ liệu phục vụ Semantic Search cho sàn thương mại điện tử.
                
                Thông tin sản phẩm:
                
                %s
                
                NHIỆM VỤ
                
                Viết thành MỘT đoạn văn ngắn khoảng 60-100 từ để tạo embedding.
                
                YÊU CẦU
                
                - Chỉ sử dụng tiếng Việt.
                - Không quảng cáo.
                - Không dùng từ như: đỉnh cao, hoàn hảo, tuyệt vời...
                - Không bịa thông tin.
                - Có thể suy luận hợp lý từ thông số.
                
                Đoạn văn phải chứa:
                
                - Tên sản phẩm.
                - Danh mục.
                - Thương hiệu.
                - Các thông số quan trọng.
                - Đối tượng sử dụng.
                - Mục đích sử dụng.
                - Trường hợp sử dụng.
                - Những đặc điểm nổi bật.
                
                Chỉ trả về đúng một đoạn văn.
                """,
                fullProductText != null ? fullProductText : "Không có thông tin");

        try {
            String safePrompt = prompt.replace("\"", "\\\"").replace("\n", "\\n");

            String requestBody = String.format("""
                    {
                        "model": "qwen2.5:3b",
                        "prompt": "%s",
                        "stream": false,
                        "options": {
                            "temperature": 0.3
                        }
                    }
                    """, safePrompt);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(OLLAMA_URL, entity, String.class);

            JsonNode root = mapper.readTree(response.getBody());
            String semanticDocument = root.path("response").asText().trim();

            log.info("Ollama AI đã đẻ ra Semantic Document: {}", semanticDocument);
            return semanticDocument;
        } catch (Exception e) {
            log.error("Lỗi gọi Ollama API (Có thể bạn chưa bật Ollama): {}", e.getMessage());
            return null;
        }
    }

    public String rewriteUserQuery(String userQuery) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(300000);
        RestTemplate restTemplate = new RestTemplate(factory);
        ObjectMapper mapper = new ObjectMapper();

        String prompt = String.format("""
                Bạn là AI phân tích ý định tìm kiếm.
                
                Câu tìm kiếm:
                
                %s
                
                NHIỆM VỤ
                
                Không trả lời câu hỏi.
                
                Viết lại thành một đoạn semantic query khoảng 30-50 từ.
                
                Bao gồm:
                
                - Danh mục sản phẩm
                - Thương hiệu nếu có
                - Mục đích sử dụng
                - Các đặc điểm người dùng mong muốn
                - Các từ đồng nghĩa nếu phù hợp
                
                Không giải thích.
                Không quảng cáo.
                Chỉ trả về một đoạn văn.
                """, userQuery);

        try {
            String safePrompt = prompt.replace("\"", "\\\"").replace("\n", "\\n");

            String requestBody = String.format("""
                    {
                        "model": "qwen2.5:3b",
                        "prompt": "%s",
                        "stream": false,
                        "options": {
                            "temperature": 0.3
                        }
                    }
                    """, safePrompt);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> request = new HttpEntity<>(requestBody, headers);

            String response = restTemplate.postForObject(OLLAMA_URL, request, String.class);

            if (response != null) {
                JsonNode root = mapper.readTree(response);
                String expandedQuery = root.path("response").asText().trim();
                log.info("Original Query: '{}' -> Expanded Query: '{}'", userQuery, expandedQuery);
                return expandedQuery;
            }
        } catch (Exception e) {
            log.error("Lỗi khi mở rộng câu query bằng AI: {}", e.getMessage());
            return userQuery;
        }
        return userQuery;
    }
}
