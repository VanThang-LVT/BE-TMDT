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

    public String rewriteUserQuery(String userQuery) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(300000);
        RestTemplate restTemplate = new RestTemplate(factory);
        ObjectMapper mapper = new ObjectMapper();

        String prompt = String.format("""
                Bạn là AI phân tích ý định tìm kiếm trên sàn thương mại điện tử Việt Nam.
                
                Câu tìm kiếm của người dùng: \"%s\"
                
                VÍ DỤ:
                - Input: "tai nghe chơi game không dây"
                - Output: "Tai nghe gaming wireless Bluetooth có micro, dành cho game thủ dùng PC hoặc console, âm thanh surround, giảm tiếng ồn, pin dài, độ trễ thấp, phù hợp chơi game bắn súng nhập vai."
                
                NHIỆM VỤ: Viết lại câu tìm kiếm thành một đoạn mô tả ngữ nghĩa khoảng 60-80 từ.
                
                QUY TẮC:
                - Giữ nguyên tên thương hiệu, model cụ thể nếu người dùng đã đề cập (iPhone, Nike, Samsung...).
                - Thêm các tên gọi khác / từ đồng nghĩa của danh mục sản phẩm.
                - Mở rộng mục đích sử dụng và đặc điểm người dùng mong muốn.
                - Thêm các cụm từ người mua thường tìm (giá tốt, chính hãng, bền, nhẹ...).
                - Không trả lời câu hỏi. Không giải thích. Không dùng gạch đầu dòng.
                - Chỉ trả về một đoạn văn liên tục.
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
