package com.lvt.tmdt.mapper;

import com.lvt.tmdt.dto.response.OrderItemResponse;
import com.lvt.tmdt.dto.response.OrderResponse;
import com.lvt.tmdt.dto.response.ShopOrderResponse;
import com.lvt.tmdt.dto.response.OrderStatusHistoryResponse;
import com.lvt.tmdt.entity.Order;
import com.lvt.tmdt.entity.OrderItem;
import com.lvt.tmdt.entity.ShopOrder;
import com.lvt.tmdt.entity.VariantAttribute;
import com.lvt.tmdt.entity.Voucher;
import com.lvt.tmdt.dto.request.OrderRequest;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.OrderStatus;
import com.lvt.tmdt.entity.Shop;
import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.entity.ProductVariant;
import com.lvt.tmdt.enums.PaymentMethod;
import com.lvt.tmdt.enums.ShopOrderStatus;
import com.lvt.tmdt.repository.ReviewRepository;
import com.lvt.tmdt.repository.VoucherRepository;
import org.springframework.stereotype.Component;
import com.lvt.tmdt.dto.response.AdminReconciliationResponse;
import com.lvt.tmdt.dto.response.SellerReconciliationResponse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class OrderMapper {

    @org.springframework.beans.factory.annotation.Autowired
    private ReviewRepository reviewRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private VoucherRepository voucherRepository;

    public Order mapToEntity(OrderRequest request, User user, BigDecimal originalAmount,
            BigDecimal totalAmount, BigDecimal discountAmount, Integer voucherId) {
        if (request == null || user == null)
            return null;

        return Order.builder()
                .user(user)
                .receiverName(request.getReceiverName())
                .receiverPhone(request.getReceiverPhone())
                .shippingAddress(request.getShippingAddress())
                .paymentMethod(request.getPaymentMethod())
                .orderStatus(OrderStatus.PENDING)
                .voucherId(voucherId)
                .totalAmount(totalAmount != null ? totalAmount : BigDecimal.ZERO)
                .discountAmount(discountAmount != null ? discountAmount : BigDecimal.ZERO)
                .shopOrders(new ArrayList<>())
                .build();
    }

    public ShopOrder mapToShopOrderEntity(Order order, Shop shop, BigDecimal subtotalAmount,
            BigDecimal commissionAmount, BigDecimal sellerAmount) {
        return ShopOrder.builder()
                .order(order)
                .shop(shop)
                .status(order.getPaymentMethod() == PaymentMethod.VNPAY ? ShopOrderStatus.UNPAID
                        : ShopOrderStatus.PENDING)
                .subtotalAmount(subtotalAmount)
                .commissionAmount(commissionAmount)
                .sellerAmount(sellerAmount)
                .orderItems(new ArrayList<>())
                .build();
    }

    public OrderItem mapToOrderItemEntity(ShopOrder shopOrder, Product product, ProductVariant variant, int quantity,
            BigDecimal price, BigDecimal subtotal) {
        return OrderItem.builder()
                .shopOrder(shopOrder)
                .product(product)
                .variant(variant)
                .quantity(quantity)
                .price(price)
                .subtotal(subtotal)
                .build();
    }

    public OrderResponse mapToResponse(Order order) {
        return mapToResponse(order, null, null);
    }

    public OrderResponse mapToResponse(Order order, String refundStatus, List<ShopOrderResponse> shopOrderResponses) {
        if (order == null)
            return null;

        if (shopOrderResponses == null && order.getShopOrders() != null) {
            shopOrderResponses = new ArrayList<>();
            for (ShopOrder so : order.getShopOrders()) {
                shopOrderResponses.add(mapShopOrderToResponse(so));
            }
        }

        String voucherCode = null;
        if (order.getVoucherId() != null) {
            voucherCode = voucherRepository.findById(order.getVoucherId())
                    .map(Voucher::getVoucherCode).orElse(null);
        }

        BigDecimal discountAmount = order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal totalAmount = order.getTotalAmount() != null ? order.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal originalAmount = totalAmount.add(discountAmount);

        return OrderResponse.builder()
                .orderId(order.getOrderId())
                .userId(order.getUser().getUserId())
                .voucherId(order.getVoucherId())
                .voucherCode(voucherCode)
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .shippingAddress(order.getShippingAddress())
                .originalAmount(originalAmount)
                .discountAmount(discountAmount)
                .totalAmount(totalAmount)
                .paymentMethod(order.getPaymentMethod())
                .orderStatus(order.getOrderStatus())
                .createdAt(order.getCreatedAt())
                .refundStatus(refundStatus)
                .shopOrders(shopOrderResponses)
                .build();
    }

    public ShopOrderResponse mapShopOrderToResponse(ShopOrder shopOrder) {
        return mapShopOrderToResponse(shopOrder, null);
    }

    public ShopOrderResponse mapShopOrderToResponse(ShopOrder shopOrder, String refundStatus) {
        if (shopOrder == null)
            return null;

        List<OrderItemResponse> itemResponses = null;
        if (shopOrder.getOrderItems() != null) {
            itemResponses = new ArrayList<>();
            for (OrderItem item : shopOrder.getOrderItems()) {
                itemResponses.add(mapOrderItemToResponse(item));
            }
        }

        List<OrderStatusHistoryResponse> historyResponses = shopOrder.getStatusHistories() != null ? shopOrder
                .getStatusHistories().stream()
                .map(history -> OrderStatusHistoryResponse.builder()
                        .oldStatus(history.getOldStatus())
                        .newStatus(history.getNewStatus())
                        .updatedByFullName(
                                history.getUpdatedBy() != null ? history.getUpdatedBy().getFullName() : "Hệ thống")
                        .createdAt(history.getCreatedAt())
                        .build())
                .sorted((h1, h2) -> h2.getCreatedAt().compareTo(h1.getCreatedAt()))
                .collect(Collectors.toList()) : new ArrayList<>();

        return ShopOrderResponse.builder()
                .shopOrderId(shopOrder.getShopOrderId())
                .shopId(shopOrder.getShop().getShopId())
                .shopName(shopOrder.getShop().getShopName())
                .subtotalAmount(shopOrder.getSubtotalAmount())
                .commissionAmount(shopOrder.getCommissionAmount())
                .sellerAmount(shopOrder.getSellerAmount())
                .status(shopOrder.getStatus())
                .createdAt(shopOrder.getCreatedAt())
                .orderItems(itemResponses)
                .statusHistories(historyResponses)
                .receiverName(shopOrder.getOrder() != null ? shopOrder.getOrder().getReceiverName() : null)
                .receiverPhone(shopOrder.getOrder() != null ? shopOrder.getOrder().getReceiverPhone() : null)
                .shippingAddress(shopOrder.getOrder() != null ? shopOrder.getOrder().getShippingAddress() : null)
                .customerName(shopOrder.getOrder() != null && shopOrder.getOrder().getUser() != null
                        ? shopOrder.getOrder().getUser().getFullName()
                        : null)
                .customerPhone(shopOrder.getOrder() != null && shopOrder.getOrder().getUser() != null
                        ? shopOrder.getOrder().getUser().getPhone()
                        : null)
                .customerEmail(shopOrder.getOrder() != null && shopOrder.getOrder().getUser() != null
                        ? shopOrder.getOrder().getUser().getEmail()
                        : null)
                .cancelReason(shopOrder.getCancelReason())
                .paymentMethod(shopOrder.getOrder() != null && shopOrder.getOrder().getPaymentMethod() != null
                        ? shopOrder.getOrder().getPaymentMethod().name()
                        : null)
                .voucherDiscount(shopOrder.getOrder() != null && shopOrder.getOrder().getDiscountAmount() != null
                        ? shopOrder.getOrder().getDiscountAmount()
                        : BigDecimal.ZERO)
                .refundStatus(refundStatus)
                .build();
    }

    public OrderItemResponse mapOrderItemToResponse(OrderItem item) {
        if (item == null)
            return null;

        String imageUrl = null;
        if (item.getVariant() != null && item.getVariant().getImageUrl() != null
                && !item.getVariant().getImageUrl().isEmpty()) {
            imageUrl = item.getVariant().getImageUrl();
        } else if (item.getProduct().getImages() != null && !item.getProduct().getImages().isEmpty()) {
            imageUrl = "/api/public/images/" + item.getProduct().getImages().get(0).getImageId();
        }

        String variantAttributes = null;
        if (item.getVariant() != null && item.getVariant().getVariantAttributes() != null) {
            StringBuilder sb = new StringBuilder();
            List<VariantAttribute> attrs = item.getVariant().getVariantAttributes();
            for (int i = 0; i < attrs.size(); i++) {
                sb.append(attrs.get(i).getValueString());
                if (i < attrs.size() - 1) {
                    sb.append(", ");
                }
            }
            variantAttributes = sb.toString();
        }
        return OrderItemResponse.builder()
                .orderItemId(item.getOrderItemId())
                .productId(item.getProduct().getProductId())
                .productName(item.getProduct().getProductName())
                .variantId(item.getVariant() != null ? item.getVariant().getVariantId() : null)
                .variantAttributes(variantAttributes)
                .imageUrl(imageUrl)
                .quantity(item.getQuantity())
                .price(item.getPrice())
                .subtotal(item.getSubtotal())
                .reviewed(reviewRepository != null
                        && reviewRepository.existsByOrderItemOrderItemId(item.getOrderItemId()))
                .build();
    }

    public SellerReconciliationResponse mapToSellerReconciliationResponse(
            long totalOrders, long completedOrders, long pendingOrders, long cancelledOrders,
            BigDecimal totalRevenue, BigDecimal totalCommission, BigDecimal totalSellerPayout,
            BigDecimal pendingSettlement, String shopName, List<Map<String, Object>> monthlyDetails,
            List<ShopOrderResponse> orderDetails) {
        return SellerReconciliationResponse.builder()
                .totalOrders(totalOrders)
                .completedOrders(completedOrders)
                .pendingOrders(pendingOrders)
                .cancelledOrders(cancelledOrders)
                .totalRevenue(totalRevenue)
                .totalCommission(totalCommission)
                .totalSellerPayout(totalSellerPayout)
                .pendingSettlement(pendingSettlement)
                .shopName(shopName)
                .monthlyDetails(monthlyDetails)
                .orderDetails(orderDetails)
                .build();
    }

    public AdminReconciliationResponse mapToAdminReconciliationResponse(
            long totalOrders, long completedOrders, long pendingOrders, long cancelledOrders,
            BigDecimal totalRevenue, BigDecimal totalCommission, BigDecimal totalSellerPayout,
            BigDecimal pendingSettlement, BigDecimal totalVoucherDiscount, BigDecimal netPlatformRevenue,
            List<Map<String, Object>> shopDetails, List<Map<String, Object>> monthlyDetails) {
        return AdminReconciliationResponse.builder()
                .totalOrders(totalOrders)
                .completedOrders(completedOrders)
                .pendingOrders(pendingOrders)
                .cancelledOrders(cancelledOrders)
                .totalRevenue(totalRevenue)
                .totalCommission(totalCommission)
                .totalSellerPayout(totalSellerPayout)
                .pendingSettlement(pendingSettlement)
                .totalVoucherDiscount(totalVoucherDiscount)
                .netPlatformRevenue(netPlatformRevenue)
                .shopDetails(shopDetails)
                .monthlyDetails(monthlyDetails)
                .build();
    }
}
