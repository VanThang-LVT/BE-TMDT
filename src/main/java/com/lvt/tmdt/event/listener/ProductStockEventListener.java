package com.lvt.tmdt.event.listener;

import com.lvt.tmdt.entity.Notification;
import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.entity.ProductVariant;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.entity.VariantAttribute;
import com.lvt.tmdt.event.ProductStockChangedEvent;
import com.lvt.tmdt.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductStockEventListener {

    private final NotificationRepository notificationRepository;

    @Async
    @EventListener
    @Transactional
    public void handleLowStockWarning(ProductStockChangedEvent event) {
        int newStock = event.getNewStock();

        if (newStock >= 2) {
            return;
        }

        Product product = event.getProduct();
        ProductVariant variant = event.getVariant();

        if (product == null || product.getShop() == null || product.getShop().getUser() == null) {
            return;
        }

        User shopOwner = product.getShop().getUser();
        String productName = product.getProductName();

        StringBuilder variantInfoBuilder = new StringBuilder();
        if (variant != null && variant.getVariantAttributes() != null && !variant.getVariantAttributes().isEmpty()) {
            List<String> attrs = new ArrayList<>();
            for (VariantAttribute va : variant.getVariantAttributes()) {
                if (va.getCategoryAttribute() != null) {
                    attrs.add(va.getCategoryAttribute().getAttrName() + ": " + va.getValueString());
                } else {
                    attrs.add(va.getValueString());
                }
            }
            variantInfoBuilder.append(" (Phân loại: ").append(String.join(", ", attrs)).append(")");
        }

        String variantInfo = variantInfoBuilder.toString();
        String title = "Cảnh báo tồn kho thấp";
        String content = String.format("Sản phẩm \"%s\"%s trong gian hàng của bạn hiện chỉ còn %d sản phẩm trong kho. Vui lòng bổ sung số lượng tồn kho!",
                productName, variantInfo, newStock);

        LocalDateTime last24h = LocalDateTime.now().minusHours(24);
        boolean existsRecentNotif = notificationRepository.existsLowStockNotificationRecent(
                shopOwner, title, productName, last24h
        );

        if (existsRecentNotif) {
            log.info("Đã bỏ qua thông báo tồn kho thấp trùng lặp cho sản phẩm: {}", productName);
            return;
        }

        Notification notification = Notification.builder()
                .user(shopOwner)
                .title(title)
                .content(content)
                .isRead(false)
                .build();

        notificationRepository.save(notification);
        log.info("Đã tạo thông báo cảnh báo tồn kho thấp cho gian hàng \"{}\" (ID: {})", product.getShop().getShopName(), product.getShop().getShopId());
    }
}
