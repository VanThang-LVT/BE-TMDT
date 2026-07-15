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
                Bạn là AI chuyên tạo dữ liệu phục vụ Semantic Search cho sàn thương mại điện tử Việt Nam.
                
                Thông tin sản phẩm:
                %s
                
                NHIỆM VỤ: Viết một đoạn văn mô tả ngữ nghĩa khoảng 150-200 từ để tạo vector embedding.
                
                QUY TẮC BẮT BUỘC:
                - Chỉ dùng tiếng Việt.
                - Không bịa thêm thông số không có trong dữ liệu.
                - Không lặp lại tên sản phẩm quá 2 lần.
                - Không dùng các từ như: đỉnh cao, hoàn hảo, tuyệt vời, siêu, cực.
                - Có thể suy luận hợp lý từ thông số (ví dụ: RAM 16GB → phù hợp đồ họa).
                
                NỘI DUNG PHẢI BAO GỒM (theo thứ tự):
                1. Tên sản phẩm, thương hiệu, danh mục.
                2. Các cách gọi khác / tên thay thế phổ biến (ví dụ: laptop = máy tính xách tay = notebook).
                3. Thông số kỹ thuật quan trọng.
                4. Đối tượng sử dụng cụ thể (học sinh, dân văn phòng, game thủ, trẻ em...).
                5. Mục đích và trường hợp sử dụng thực tế (học online, chơi game, đi làm, tặng quà...).
                6. Các cụm từ người mua hay tìm kiếm (ví dụ: giá tốt, chính hãng, bền, nhẹ, pin lâu).
                
                Chỉ trả về đúng một đoạn văn liên tục, không có gạch đầu dòng.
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
}
