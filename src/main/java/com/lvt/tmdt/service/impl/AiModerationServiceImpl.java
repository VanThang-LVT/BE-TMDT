package com.lvt.tmdt.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.entity.ProductApprovalHistory;
import com.lvt.tmdt.entity.Role;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.ApprovalStatus;
import com.lvt.tmdt.enums.ProductStatus;
import com.lvt.tmdt.repository.ProductRepository;
import com.lvt.tmdt.repository.ProductApprovalHistoryRepository;
import com.lvt.tmdt.repository.RoleRepository;
import com.lvt.tmdt.repository.UserRepository;
import com.lvt.tmdt.service.intf.AiModerationService;
import com.lvt.tmdt.service.intf.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiModerationServiceImpl implements AiModerationService {

    private final ProductRepository productRepository;
    private final ProductApprovalHistoryRepository productApprovalHistoryRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final NotificationService notificationService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    @Async
    @Transactional
    public void moderateProductAsync(Integer productId, String fullText) {

        try {
            Thread.sleep(1000);

            Optional<Product> optionalProduct = productRepository.findById(productId);
            if (optionalProduct.isEmpty()) {
                log.error("Không tìm thấy sản phẩm ID {} để kiểm duyệt.", productId);
                return;
            }

            Product product = optionalProduct.get();

            String prompt = buildPrompt(fullText);
            String aiResponse = callOllamaApi(prompt);

            if (aiResponse != null) {
                log.info("Ollama AI Phán Quyết cho sản phẩm ID {}:\n{}", productId, aiResponse);
                processAiDecision(product, aiResponse);
                productRepository.save(product);
                log.info("Cập nhật thành công trạng thái sản phẩm ID: {}. Trạng thái mới: {}", productId,
                        product.getStatus());
            }

        } catch (Exception e) {
            log.error("Lỗi trong quá trình AI kiểm duyệt sản phẩm ID {}: {}", productId, e.getMessage(), e);
        }
    }

    private String buildPrompt(String fullText) {
        return "Bạn là một AI kiểm duyệt sản phẩm cho sàn thương mại điện tử.\n" +
                "Nhiệm vụ: Đánh giá xem sản phẩm này có vi phạm chính sách không (vũ khí, ma túy, hàng giả, khiêu dâm, thông tin lừa đảo).\n" +
                "QUY TẮC QUYẾT ĐỊNH (RẤT QUAN TRỌNG):\n" +
                "1. Nếu sản phẩm hoàn toàn bình thường, an toàn và KHÔNG vi phạm chính sách -> Bắt buộc trả về \"APPROVE\".\n" +
                "2. Nếu chắc chắn sản phẩm vi phạm chính sách -> Trả về \"REJECT\".\n" +
                "3. Chỉ trả về \"PENDING\" nếu nội dung quá mập mờ, không thể xác định.\n\n" +
                "Thông tin chi tiết sản phẩm: " + fullText + "\n\n" +
                "Hãy trả về ĐÚNG MỘT định dạng JSON nguyên thủy (không có markdown ```json), ví dụ:\n" +
                "{\"action\": \"APPROVE\", \"reason\": \"Sản phẩm hợp lệ, không vi phạm chính sách\"}";
    }

    private String callOllamaApi(String prompt) {
        String url = "http://localhost:11434/api/generate";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        String safePrompt = prompt.replace("\"", "\\\"").replace("\n", "\\n");
        String requestBody = String.format("""
                {
                    "model": "qwen2.5:3b",
                    "prompt": "%s",
                    "stream": false,
                    "options": {
                        "temperature": 0.1
                    }
                }
                """, safePrompt);

        HttpEntity<String> request = new HttpEntity<>(requestBody, headers);

        try {
            String responseString = restTemplate.postForObject(url, request, String.class);
            JsonNode root = objectMapper.readTree(responseString);
            return root.path("response").asText();
        } catch (Exception e) {
            log.error("Gọi Ollama API thất bại: {}", e.getMessage());
            return null;
        }
    }

    private void processAiDecision(Product product, String aiResponse) {
        try {
            String cleanJson = aiResponse.replaceAll("```json", "").replaceAll("```", "").trim();
            JsonNode decisionNode = objectMapper.readTree(cleanJson);

            String action = decisionNode.path("action").asText();
            String reason = decisionNode.path("reason").asText();

            log.info("Quyết định của AI cho Sản phẩm {}: {} - {}", product.getProductId(), action, reason);

            applyDecisionAndNotify(product, action, reason);

        } catch (Exception e) {
            log.error("Lỗi khi đọc chuỗi JSON từ AI: {}. Phản hồi gốc: {}", e.getMessage(), aiResponse);
            product.setStatus(ProductStatus.PENDING);
        }
    }

    private void applyDecisionAndNotify(Product product, String action, String reason) {
        if ("APPROVE".equalsIgnoreCase(action)) {
            product.setStatus(ProductStatus.ACTIVE);
        } else if ("REJECT".equalsIgnoreCase(action)) {
            product.setStatus(ProductStatus.REJECTED);
        } else {
            product.setStatus(ProductStatus.PENDING);
            return;
        }

        Role adminRole = roleRepository.findByRoleName("ADMIN").orElse(null);
        User admin = null;
        if (adminRole != null) {
            List<User> admins = userRepository.findByRolesContaining(adminRole);
            if (!admins.isEmpty()) {
                admin = admins.get(0);
            }
        }
        if (admin != null) {
            ProductApprovalHistory history = ProductApprovalHistory.builder()
                    .product(product)
                    .admin(admin)
                    .status("APPROVE".equalsIgnoreCase(action) ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED)
                    .note("AI TỰ ĐỘNG KIỂM DUYỆT: " + reason)
                    .build();
            productApprovalHistoryRepository.save(history);
        }

        String notifTitle = "APPROVE".equalsIgnoreCase(action) ? "Sản phẩm được phê duyệt tự động"
                : "Sản phẩm bị từ chối tự động";
        String notifContent = "Sản phẩm '" + product.getProductName() + "' của bạn đã " +
                ("APPROVE".equalsIgnoreCase(action) ? "được AI phê duyệt." : "bị AI từ chối. Lý do: " + reason);
        notificationService.createNotification(product.getShop().getUser(), notifTitle, notifContent);
    }
}
