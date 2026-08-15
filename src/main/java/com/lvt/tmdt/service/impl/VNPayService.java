package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.config.VNPayConfig;
import com.lvt.tmdt.entity.Payment;
import com.lvt.tmdt.entity.PaymentTransaction;
import com.lvt.tmdt.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class VNPayService {

    private final VNPayConfig vnPayConfig;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    public boolean refundPayment(Payment payment, BigDecimal refundAmount, String ipAddress, String requestedBy) {
        if (!"VNPAY".equalsIgnoreCase(payment.getPaymentMethod())) {
            return false;
        }

        try {
            String vnp_RequestId = UUID.randomUUID().toString().replace("-", "");
            String vnp_Version = VNPayConfig.vnp_Version;
            String vnp_Command = "refund";
            String vnp_TmnCode = vnPayConfig.getVnp_TmnCode();
            String vnp_TransactionType = "03";
            String vnp_TxnRef = String.valueOf(payment.getOrder().getOrderId());
            long amount = refundAmount.longValue() * 100;
            String vnp_Amount = String.valueOf(amount);
            String vnp_OrderInfo = "Hoan tien don hang " + vnp_TxnRef;
            String vnp_TransactionNo = payment.getTransactionCode();
            
            if (vnp_TransactionNo == null || payment.getPaidAt() == null) {
                log.error("Hoàn tiền VNPAY: Thiếu mã giao dịch hoặc ngày thanh toán");
                return false;
            }
            
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
            String vnp_TransactionDate = formatter.format(payment.getPaidAt());
            String vnp_CreateBy = requestedBy;
            String vnp_CreateDate = formatter.format(LocalDateTime.now());
            String vnp_IpAddr = ipAddress;

            String hashData = vnp_RequestId + "|" + vnp_Version + "|" + vnp_Command + "|" + vnp_TmnCode + "|" + 
                              vnp_TransactionType + "|" + vnp_TxnRef + "|" + vnp_Amount + "|" + vnp_TransactionNo + "|" + 
                              vnp_TransactionDate + "|" + vnp_CreateBy + "|" + vnp_CreateDate + "|" + vnp_IpAddr + "|" + vnp_OrderInfo;

            String vnp_SecureHash = VNPayConfig.hmacSHA512(vnPayConfig.getSecretKey(), hashData);

            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("vnp_RequestId", vnp_RequestId);
            requestBody.put("vnp_Version", vnp_Version);
            requestBody.put("vnp_Command", vnp_Command);
            requestBody.put("vnp_TmnCode", vnp_TmnCode);
            requestBody.put("vnp_TransactionType", vnp_TransactionType);
            requestBody.put("vnp_TxnRef", vnp_TxnRef);
            requestBody.put("vnp_Amount", vnp_Amount);
            requestBody.put("vnp_TransactionNo", vnp_TransactionNo);
            requestBody.put("vnp_TransactionDate", vnp_TransactionDate);
            requestBody.put("vnp_CreateBy", vnp_CreateBy);
            requestBody.put("vnp_CreateDate", vnp_CreateDate);
            requestBody.put("vnp_IpAddr", vnp_IpAddr);
            requestBody.put("vnp_OrderInfo", vnp_OrderInfo);
            requestBody.put("vnp_SecureHash", vnp_SecureHash);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(requestBody, headers);

            String refundUrl = vnPayConfig.getVnp_PayUrl().replace("/paymentv2/vpcpay.html", "/merchant_webapi/api/transaction");

            log.info("API Refund: {}", refundUrl);
            
            Map<String, Object> response = restTemplate.postForObject(refundUrl, entity, Map.class);
            
            if (response != null) {
                String responseCode = (String) response.get("vnp_ResponseCode");
                String message = (String) response.get("vnp_Message");
                
                log.info("Phản hồi hoàn tiền VNPAY: {} - {}", responseCode, message);
                
                PaymentTransaction transactionLog = PaymentTransaction.builder()
                        .payment(payment)
                        .gatewayName("VNPAY")
                        .gatewayTransactionCode(vnp_TransactionNo)
                        .amount(refundAmount)
                        .transactionStatus("00".equals(responseCode) ? "HOAN_TIEN_THANH_CONG" : "HOAN_TIEN_THAT_BAI")
                        .build();
                paymentTransactionRepository.save(transactionLog);
                
                return "00".equals(responseCode);
            } else {
                PaymentTransaction transactionLog = PaymentTransaction.builder()
                        .payment(payment)
                        .gatewayName("VNPAY")
                        .gatewayTransactionCode(vnp_TransactionNo)
                        .amount(refundAmount)
                        .transactionStatus("HOAN_TIEN_THAT_BAI")
                        .build();
                paymentTransactionRepository.save(transactionLog);
            }
        } catch (Exception e) {
            log.error("Lỗi khi gọi API hoàn tiền VNPAY", e);
            try {
                PaymentTransaction transactionLog = PaymentTransaction.builder()
                        .payment(payment)
                        .gatewayName("VNPAY")
                        .gatewayTransactionCode(payment.getTransactionCode() != null ? payment.getTransactionCode() : "N/A")
                        .amount(refundAmount)
                        .transactionStatus("HOAN_TIEN_THAT_BAI")
                        .build();
                paymentTransactionRepository.save(transactionLog);
            } catch (Exception ex) {
                log.error("Lỗi khi ghi nhận giao dịch hoàn tiền thất bại", ex);
            }
        }
        return false;
    }
}
