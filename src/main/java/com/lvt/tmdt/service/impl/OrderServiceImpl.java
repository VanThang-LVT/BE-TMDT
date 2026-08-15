package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.config.VNPayConfig;
import com.lvt.tmdt.dto.request.OrderRequest;
import com.lvt.tmdt.dto.response.OrderResponse;
import com.lvt.tmdt.entity.*;
import com.lvt.tmdt.enums.CommissionStatus;
import com.lvt.tmdt.enums.PaymentMethod;
import com.lvt.tmdt.enums.ShopOrderStatus;
import com.lvt.tmdt.enums.OrderStatus;
import com.lvt.tmdt.dto.response.ShopOrderResponse;
import com.lvt.tmdt.dto.response.AdminReconciliationResponse;
import com.lvt.tmdt.dto.response.SellerReconciliationResponse;
import com.lvt.tmdt.mapper.OrderMapper;
import com.lvt.tmdt.repository.*;
import com.lvt.tmdt.service.intf.OrderService;
import com.lvt.tmdt.service.intf.EmailService;
import com.lvt.tmdt.service.intf.VoucherService;
import com.lvt.tmdt.event.ProductStockChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private VNPayService vnPayService;

    @Autowired
    private CommissionConfigRepository commissionConfigRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ShopOrderRepository shopOrderRepository;

    @Autowired
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private VoucherService voucherService;

    @Autowired
    private VoucherRepository voucherRepository;

    @Autowired
    private VoucherUsageRepository voucherUsageRepository;

    @Override
    @Transactional
    public OrderResponse placeOrder(Integer userId, OrderRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        List<CartItem> cartItems = validateCartItems(request.getCartItemIds());
        OrderTotalsResult totals = calculateOrderTotals(cartItems);
        Voucher appliedVoucher = resolveVoucher(request.getVoucherId(), totals.originalAmount, userId);

        BigDecimal discountAmount = appliedVoucher != null
                ? voucherService.calculateDiscount(appliedVoucher, totals.originalAmount)
                : BigDecimal.ZERO;
        BigDecimal totalAmount = totals.originalAmount.subtract(discountAmount).max(BigDecimal.ZERO);

        Order savedOrder = buildAndPersistOrder(user, request, totals, appliedVoucher, discountAmount, totalAmount);

        recordVoucherUsage(appliedVoucher, user, savedOrder);
        createPaymentRecord(savedOrder);
        sendSellerNotifications(savedOrder, user);
        cartItemRepository.deleteAll(cartItems);
        sendOrderConfirmationEmailAsync(savedOrder);

        List<ShopOrderResponse> shopOrderResponses = savedOrder.getShopOrders() != null
                ? savedOrder.getShopOrders().stream()
                        .map(so -> orderMapper.mapShopOrderToResponse(so, calculateRefundStatusForShopOrder(so)))
                        .collect(Collectors.toList())
                : null;
        String parentRefundStatus = calculateRefundStatusForOrder(savedOrder);
        return orderMapper.mapToResponse(savedOrder, parentRefundStatus, shopOrderResponses);
    }

    // Inner class truyền dữ liệu giữa các private methods
    private static class OrderTotalsResult {
        final Map<Shop, List<CartItem>> itemsByShop;
        final Map<Shop, BigDecimal> shopSubtotals;
        final Map<Shop, BigDecimal> shopCommissions;
        final BigDecimal originalAmount;

        OrderTotalsResult(Map<Shop, List<CartItem>> itemsByShop,
                Map<Shop, BigDecimal> shopSubtotals,
                Map<Shop, BigDecimal> shopCommissions,
                BigDecimal originalAmount) {
            this.itemsByShop = itemsByShop;
            this.shopSubtotals = shopSubtotals;
            this.shopCommissions = shopCommissions;
            this.originalAmount = originalAmount;
        }
    }

    // Xác thực giỏ hàng
    private List<CartItem> validateCartItems(List<Long> cartItemIds) {
        List<CartItem> cartItems = cartItemRepository.findAllById(cartItemIds);
        if (cartItems.isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng trống hoặc không hợp lệ");
        }
        return cartItems;
    }

    // Tính toán tổng tiền & hoa hồng
    private OrderTotalsResult calculateOrderTotals(List<CartItem> cartItems) {
        Map<Shop, List<CartItem>> itemsByShop = new HashMap<>();
        Map<Shop, BigDecimal> shopSubtotals = new HashMap<>();
        Map<Shop, BigDecimal> shopCommissions = new HashMap<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem item : cartItems) {
            Shop shop = item.getProduct().getShop();
            itemsByShop.computeIfAbsent(shop, k -> new ArrayList<>()).add(item);
            shopSubtotals.putIfAbsent(shop, BigDecimal.ZERO);
            shopCommissions.putIfAbsent(shop, BigDecimal.ZERO);

            BigDecimal price = item.getProductVariant() != null
                    ? item.getProductVariant().getPrice()
                    : item.getProduct().getPrice();
            BigDecimal itemSubtotal = price.multiply(BigDecimal.valueOf(item.getQuantity()));
            shopSubtotals.merge(shop, itemSubtotal, BigDecimal::add);
            totalAmount = totalAmount.add(itemSubtotal);

            // Tìm danh mục cha gốc để lấy tỷ lệ hoa hồng
            Category rootCategory = item.getProduct().getCategory();
            while (rootCategory.getParentId() != null) {
                Category parent = categoryRepository.findById(rootCategory.getParentId()).orElse(null);
                if (parent == null)
                    break;
                rootCategory = parent;
            }
            CommissionConfig config = commissionConfigRepository
                    .findLatestByCategoryAndStatus(rootCategory.getCategoryId(), CommissionStatus.ACTIVE)
                    .orElse(null);
            BigDecimal commRate = config != null ? config.getCommissionRate() : BigDecimal.valueOf(0.05);
            shopCommissions.merge(shop, itemSubtotal.multiply(commRate), BigDecimal::add);
        }

        return new OrderTotalsResult(itemsByShop, shopSubtotals, shopCommissions, totalAmount);
    }

    // Xử lý & validate voucher
    private Voucher resolveVoucher(Integer voucherId, BigDecimal originalAmount, Integer userId) {
        if (voucherId == null) {
            return null;
        }
        Voucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getStatus() == com.lvt.tmdt.enums.VoucherStatus.ACTIVE &&
                        v.getStartDate().isBefore(LocalDateTime.now()) &&
                        v.getEndDate().isAfter(LocalDateTime.now()) &&
                        v.getUsedQuantity() < v.getQuantity() &&
                        (v.getMinOrderAmount() == null || originalAmount.compareTo(v.getMinOrderAmount()) >= 0))
                .orElseThrow(() -> new IllegalArgumentException("Voucher không hợp lệ hoặc đã hết hạn"));

        if (voucherUsageRepository.existsByVoucher_VoucherIdAndUser_UserId(voucher.getVoucherId(), userId)) {
            throw new IllegalArgumentException("Bạn đã sử dụng voucher này rồi");
        }
        return voucher;
    }

    // Tạo đơn hàng, kiểm tra & trừ tồn kho
    private Order buildAndPersistOrder(User user, OrderRequest request, OrderTotalsResult totals,
            Voucher appliedVoucher, BigDecimal discountAmount, BigDecimal totalAmount) {
        Order order = orderMapper.mapToEntity(request, user, totals.originalAmount, totalAmount, discountAmount,
                appliedVoucher != null ? appliedVoucher.getVoucherId() : null);

        for (Shop shop : totals.itemsByShop.keySet()) {
            BigDecimal shopSubtotal = totals.shopSubtotals.get(shop);
            BigDecimal commission = totals.shopCommissions.get(shop);
            ShopOrder shopOrder = orderMapper.mapToShopOrderEntity(
                    order, shop, shopSubtotal, commission, shopSubtotal.subtract(commission));

            for (CartItem cartItem : totals.itemsByShop.get(shop)) {
                Product product = cartItem.getProduct();
                ProductVariant variant = cartItem.getProductVariant();
                int quantity = cartItem.getQuantity();

                BigDecimal itemPrice = variant != null ? variant.getPrice() : product.getPrice();
                int availableStock = variant != null ? variant.getStockQuantity() : product.getStockQuantity();

                if (availableStock < quantity) {
                    throw new IllegalArgumentException(
                            "Sản phẩm " + product.getProductName() + " không đủ số lượng trong kho");
                }

                // Cập nhật stock và kiểm tra tồn kho
                int newStock = availableStock - quantity;
                if (variant != null) {
                    variant.setStockQuantity(newStock);
                    productVariantRepository.save(variant);
                    eventPublisher.publishEvent(new ProductStockChangedEvent(this, product, variant, newStock));
                } else {
                    product.setStockQuantity(newStock);
                    productRepository.save(product);
                    eventPublisher.publishEvent(new ProductStockChangedEvent(this, product, null, newStock));
                }

                BigDecimal itemSubtotal = itemPrice.multiply(BigDecimal.valueOf(quantity));
                shopOrder.getOrderItems().add(
                        orderMapper.mapToOrderItemEntity(shopOrder, product, variant, quantity, itemPrice,
                                itemSubtotal));
            }
            order.getShopOrders().add(shopOrder);
        }

        return orderRepository.save(order);
    }

    // Ghi nhận sử dụng voucher
    private void recordVoucherUsage(Voucher appliedVoucher, User user, Order savedOrder) {
        if (appliedVoucher == null)
            return;
        appliedVoucher.setUsedQuantity(appliedVoucher.getUsedQuantity() + 1);
        voucherRepository.save(appliedVoucher);
        voucherUsageRepository.save(VoucherUsage.builder()
                .voucher(appliedVoucher)
                .user(user)
                .order(savedOrder)
                .build());
    }

    // Tạo bản ghi thanh toán
    private void createPaymentRecord(Order savedOrder) {
        paymentRepository.save(Payment.builder()
                .order(savedOrder)
                .paymentMethod(savedOrder.getPaymentMethod().name())
                .amount(savedOrder.getTotalAmount())
                .paymentStatus(savedOrder.getPaymentMethod() == PaymentMethod.COD ? "UNPAID" : "PENDING")
                .build());
    }

    // Gửi thông báo cho seller (chỉ COD)
    private void sendSellerNotifications(Order savedOrder, User user) {
        if (savedOrder.getPaymentMethod() != PaymentMethod.COD)
            return;
        for (ShopOrder shopOrder : savedOrder.getShopOrders()) {
            StringBuilder content = new StringBuilder();
            content.append("Khách hàng ").append(user.getFullName()).append(" vừa đặt mua:\n");
            for (OrderItem item : shopOrder.getOrderItems()) {
                content.append("- ").append(item.getProduct().getProductName());
                if (item.getVariant() != null) {
                    List<String> attrs = new ArrayList<>();
                    for (VariantAttribute attr : item.getVariant().getVariantAttributes()) {
                        attrs.add(attr.getCategoryAttribute().getAttrName() + ": " + attr.getValueString());
                    }
                    content.append(" (").append(String.join(", ", attrs)).append(")");
                }
                content.append(" x").append(item.getQuantity()).append("\n");
            }
            notificationRepository.save(Notification.builder()
                    .user(shopOrder.getShop().getUser())
                    .title("Đơn hàng mới")
                    .content(content.toString().trim())
                    .isRead(false)
                    .build());
        }
    }

    // Gửi email xác nhận
    private void sendOrderConfirmationEmailAsync(Order savedOrder) {
        if (savedOrder.getPaymentMethod() != PaymentMethod.COD)
            return;
        new Thread(() -> {
            try {
                Thread.sleep(1000);
                emailService.sendOrderConfirmationEmail(savedOrder.getOrderId());
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }).start();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(Integer userId) {
        return orderRepository.findByUser_UserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(order -> {
                    List<ShopOrderResponse> shopOrderResponses = order.getShopOrders() != null
                            ? order.getShopOrders().stream()
                                    .map(so -> orderMapper.mapShopOrderToResponse(so,
                                            calculateRefundStatusForShopOrder(so)))
                                    .collect(Collectors.toList())
                            : null;
                    String parentRefundStatus = calculateRefundStatusForOrder(order);
                    return orderMapper.mapToResponse(order, parentRefundStatus, shopOrderResponses);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShopOrderResponse> getSellerOrders(Integer userId, String keyword, List<ShopOrderStatus> statuses,
            LocalDateTime startDate, LocalDateTime endDate, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));
        Shop shop = shopRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException("Bạn chưa có gian hàng"));

        Page<ShopOrder> page = shopOrderRepository.findSellerOrdersFiltered(
                shop.getShopId(),
                keyword,
                statuses != null && statuses.isEmpty() ? null : statuses,
                startDate,
                endDate,
                pageable);
        return page.map(so -> orderMapper.mapShopOrderToResponse(so, calculateRefundStatusForShopOrder(so)));
    }

    @Override
    @Transactional
    public ShopOrderResponse updateShopOrderStatus(Integer userId, Long shopOrderId, ShopOrderStatus status,
            String cancelReason) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));
        Shop shop = shopRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException("Bạn chưa có gian hàng"));

        ShopOrder shopOrder = shopOrderRepository.findById(shopOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng của shop"));

        if (!shopOrder.getShop().getShopId().equals(shop.getShopId())) {
            throw new IllegalArgumentException("Đơn hàng không thuộc về gian hàng của bạn");
        }

        if (shopOrder.getStatus() == ShopOrderStatus.CANCELLED || shopOrder.getStatus() == ShopOrderStatus.COMPLETED) {
            throw new IllegalArgumentException("Không thể thay đổi trạng thái của đơn hàng đã Hoàn thành hoặc Đã hủy");
        }

        if (status == ShopOrderStatus.CANCELLED) {
            if (shopOrder.getStatus() != ShopOrderStatus.UNPAID && shopOrder.getStatus() != ShopOrderStatus.PENDING) {
                throw new IllegalArgumentException(
                        "Người bán chỉ có thể hủy đơn hàng khi đang chờ thanh toán hoặc chờ xác nhận");
            }
        }

        String oldStatusStr = shopOrder.getStatus().name();
        String newStatusStr = status.name();

        shopOrder.setStatus(status);
        if (status == ShopOrderStatus.CANCELLED && cancelReason != null) {
            shopOrder.setCancelReason(cancelReason);
        }
        ShopOrder saved = shopOrderRepository.save(shopOrder);

        Order parentOrder = saved.getOrder();
        boolean allFinished = parentOrder.getShopOrders().stream()
                .allMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED
                        || so.getStatus() == ShopOrderStatus.CANCELLED);

        if (allFinished) {
            boolean hasCompleted = parentOrder.getShopOrders().stream()
                    .anyMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED);
            if (hasCompleted) {
                parentOrder.setOrderStatus(OrderStatus.COMPLETED);
            } else {
                parentOrder.setOrderStatus(OrderStatus.CANCELLED);
            }
            orderRepository.save(parentOrder);
        }

        boolean refundSuccess = true;
        if (status == ShopOrderStatus.CANCELLED) {
            refundSuccess = processRefundIfVnpay(saved);
            restoreStock(saved);

            String notifTitle = "Đơn hàng đã bị hủy";
            String notifContent = String.format("Đơn hàng #%s của bạn từ gian hàng %s đã bị hủy. Lý do: %s",
                    saved.getOrder().getOrderId(),
                    shop.getShopName(),
                    cancelReason != null ? cancelReason : "Không có lý do");
            Notification notification = Notification.builder()
                    .user(saved.getOrder().getUser())
                    .title(notifTitle)
                    .content(notifContent)
                    .isRead(false)
                    .build();
            notificationRepository.save(notification);
        }

        OrderStatusHistory history = OrderStatusHistory.builder()
                .shopOrder(saved)
                .oldStatus(oldStatusStr)
                .newStatus(newStatusStr)
                .updatedBy(user)
                .build();
        orderStatusHistoryRepository.save(history);

        String refundStatus = calculateRefundStatusForShopOrder(saved);
        ShopOrderResponse response = orderMapper.mapShopOrderToResponse(saved, refundStatus);
        if (!refundSuccess) {
            response.setWarningMessage(
                    "Đã huỷ đơn thành công. TUY NHIÊN, hệ thống gặp lỗi khi gửi yêu cầu hoàn tiền VNPAY tự động! Vui lòng báo lại cho Quản trị viên (Admin) sàn để trực tiếp đối soát và xử lý hoàn tiền cho khách hàng.");
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> getOrderCountsByStatus(Integer userId) {
        Shop shop = shopRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng chưa có gian hàng"));

        List<Object[]> results = shopOrderRepository.countOrdersByStatus(shop.getShopId());
        Map<String, Long> counts = new HashMap<>();

        for (ShopOrderStatus status : ShopOrderStatus.values()) {
            if (status != ShopOrderStatus.UNPAID) {
                counts.put(status.name(), 0L);
            }
        }

        for (Object[] row : results) {
            ShopOrderStatus status = (ShopOrderStatus) row[0];
            Long count = (Long) row[1];
            counts.put(status.name(), count);
        }

        return counts;
    }

    @Override
    @Transactional
    public ShopOrderResponse completeShopOrder(Integer userId, Long shopOrderId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        ShopOrder shopOrder = shopOrderRepository.findById(shopOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kiện hàng"));

        if (!shopOrder.getOrder().getUser().getUserId().equals(userId)) {
            throw new IllegalArgumentException("Đơn hàng không thuộc về tài khoản của bạn");
        }

        if (shopOrder.getStatus() != ShopOrderStatus.SHIPPING) {
            throw new IllegalArgumentException("Chỉ có thể xác nhận nhận hàng khi đơn hàng đang được giao");
        }

        String oldStatusStr = shopOrder.getStatus().name();
        shopOrder.setStatus(ShopOrderStatus.COMPLETED);
        ShopOrder saved = shopOrderRepository.save(shopOrder);

        OrderStatusHistory history = OrderStatusHistory.builder()
                .shopOrder(saved)
                .oldStatus(oldStatusStr)
                .newStatus(ShopOrderStatus.COMPLETED.name())
                .updatedBy(user)
                .build();
        orderStatusHistoryRepository.save(history);

        Order parentOrder = shopOrder.getOrder();
        boolean allFinished = parentOrder.getShopOrders().stream()
                .allMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED
                        || so.getStatus() == ShopOrderStatus.CANCELLED);

        if (allFinished) {
            boolean hasCompleted = parentOrder.getShopOrders().stream()
                    .anyMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED);
            if (hasCompleted) {
                parentOrder.setOrderStatus(OrderStatus.COMPLETED);
            } else {
                parentOrder.setOrderStatus(OrderStatus.CANCELLED);
            }
            orderRepository.save(parentOrder);
        }

        String refundStatus = calculateRefundStatusForShopOrder(saved);
        return orderMapper.mapShopOrderToResponse(saved, refundStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminReconciliationResponse getAdminReconciliation(String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start;
        LocalDateTime end;

        if ("week".equalsIgnoreCase(period)) {
            start = now.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                    .withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusDays(7).minusNanos(1);
        } else if ("year".equalsIgnoreCase(period)) {
            start = now.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusYears(1).minusNanos(1);
        } else {
            start = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusMonths(1).minusNanos(1);
        }

        List<Object[]> statusRows = shopOrderRepository.getAdminReconciliationSummary(start, end);

        long totalOrders = 0, completedOrders = 0, pendingOrders = 0, cancelledOrders = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalCommission = BigDecimal.ZERO;
        BigDecimal totalSellerPayout = BigDecimal.ZERO;
        BigDecimal pendingSettlement = BigDecimal.ZERO;

        for (Object[] row : statusRows) {
            ShopOrderStatus status = (ShopOrderStatus) row[0];
            long cnt = (Long) row[1];
            BigDecimal sub = toBigDecimal(row[2]);
            BigDecimal com = toBigDecimal(row[3]);
            BigDecimal sel = toBigDecimal(row[4]);
            totalOrders += cnt;
            if (status == ShopOrderStatus.COMPLETED) {
                completedOrders = cnt;
                totalRevenue = totalRevenue.add(sub);
                totalCommission = totalCommission.add(com);
                totalSellerPayout = totalSellerPayout.add(sel);
            } else if (status == ShopOrderStatus.CANCELLED) {
                cancelledOrders = cnt;
            } else {
                pendingOrders += cnt;
                pendingSettlement = pendingSettlement.add(sel);
            }
        }

        List<Object[]> shopRows = shopOrderRepository.getAdminReconciliationByShop(start, end);
        List<Map<String, Object>> shopDetails = new ArrayList<>();
        for (Object[] row : shopRows) {
            Map<String, Object> shopMap = new HashMap<>();
            shopMap.put("shopId", row[0]);
            shopMap.put("shopName", row[1]);
            shopMap.put("totalOrders", row[2]);
            shopMap.put("completedOrders", row[3]);
            shopMap.put("totalRevenue", row[4]);
            shopMap.put("totalCommission", row[5]);
            shopMap.put("sellerPayout", row[6]);
            shopMap.put("pendingAmount", row[7]);
            shopDetails.add(shopMap);
        }

        List<Object[]> monthRows;
        if ("week".equalsIgnoreCase(period)) {
            monthRows = shopOrderRepository.getAdminWeeklyReconciliation(start, end);
        } else if ("year".equalsIgnoreCase(period)) {
            monthRows = shopOrderRepository.getAdminYearlyReconciliation(start, end);
        } else {
            monthRows = shopOrderRepository.getAdminMonthlyReconciliation(start, end);
        }
        List<Map<String, Object>> monthlyDetails = buildMonthlyList(monthRows, period);

        BigDecimal totalVoucherDiscount = orderRepository.getTotalVoucherDiscountSponsored(start, end);
        BigDecimal netPlatformRevenue = totalCommission.subtract(totalVoucherDiscount);

        return orderMapper.mapToAdminReconciliationResponse(
                totalOrders, completedOrders, pendingOrders, cancelledOrders,
                totalRevenue, totalCommission, totalSellerPayout, pendingSettlement,
                totalVoucherDiscount, netPlatformRevenue, shopDetails, monthlyDetails);
    }

    @Override
    @Transactional(readOnly = true)
    public SellerReconciliationResponse getSellerReconciliation(Integer userId, String period) {
        Shop shop = shopRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Bạn chưa có gian hàng!"));
        Integer shopId = shop.getShopId();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start;
        LocalDateTime end;

        if ("week".equalsIgnoreCase(period)) {
            start = now.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                    .withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusDays(7).minusNanos(1);
        } else if ("year".equalsIgnoreCase(period)) {
            start = now.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusYears(1).minusNanos(1);
        } else {
            start = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            end = start.plusMonths(1).minusNanos(1);
        }

        List<Object[]> statusRows = shopOrderRepository.getSellerReconciliationSummary(shopId, start, end);

        long totalOrders = 0, completedOrders = 0, pendingOrders = 0, cancelledOrders = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalCommission = BigDecimal.ZERO;
        BigDecimal totalSellerPayout = BigDecimal.ZERO;
        BigDecimal pendingSettlement = BigDecimal.ZERO;

        for (Object[] row : statusRows) {
            ShopOrderStatus status = (ShopOrderStatus) row[0];
            long cnt = (Long) row[1];
            BigDecimal sub = toBigDecimal(row[2]);
            BigDecimal com = toBigDecimal(row[3]);
            BigDecimal sel = toBigDecimal(row[4]);
            totalOrders += cnt;
            if (status == ShopOrderStatus.COMPLETED) {
                completedOrders = cnt;
                totalRevenue = totalRevenue.add(sub);
                totalCommission = totalCommission.add(com);
                totalSellerPayout = totalSellerPayout.add(sel);
            } else if (status == ShopOrderStatus.CANCELLED) {
                cancelledOrders = cnt;
            } else {
                pendingOrders += cnt;
                pendingSettlement = pendingSettlement.add(sel);
            }
        }

        List<Object[]> monthRows;
        if ("week".equalsIgnoreCase(period)) {
            monthRows = shopOrderRepository.getSellerWeeklyReconciliation(shopId, start, end);
        } else if ("year".equalsIgnoreCase(period)) {
            monthRows = shopOrderRepository.getSellerYearlyReconciliation(shopId, start, end);
        } else {
            monthRows = shopOrderRepository.getSellerMonthlyReconciliation(shopId, start, end);
        }
        List<Map<String, Object>> monthlyDetails = buildMonthlyList(monthRows, period);

        List<ShopOrder> orders = shopOrderRepository.getSellerReconciliationOrders(shopId, start, end);
        List<ShopOrderResponse> orderDetails = orders.stream()
                .map(so -> orderMapper.mapShopOrderToResponse(so, calculateRefundStatusForShopOrder(so)))
                .collect(Collectors.toList());

        return orderMapper.mapToSellerReconciliationResponse(
                totalOrders, completedOrders, pendingOrders, cancelledOrders,
                totalRevenue, totalCommission, totalSellerPayout, pendingSettlement,
                shop.getShopName(), monthlyDetails, orderDetails);
    }

    private List<Map<String, Object>> buildMonthlyList(List<Object[]> rows, String period) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Map<String, Object>> map = new java.util.LinkedHashMap<>();

        if ("week".equalsIgnoreCase(period)) {
            for (int i = 0; i < 7; i++) {
                String label = "w-" + i;
                Map<String, Object> details = new HashMap<>();
                details.put("month", label);
                details.put("orderCount", 0L);
                details.put("revenue", BigDecimal.ZERO);
                details.put("commission", BigDecimal.ZERO);
                details.put("sellerPayout", BigDecimal.ZERO);
                map.put(label, details);
            }
            for (Object[] row : rows) {
                int weekday = ((Number) row[0]).intValue();
                String label = "w-" + weekday;
                Map<String, Object> details = map.get(label);
                if (details != null) {
                    details.put("orderCount", ((Number) row[1]).longValue());
                    details.put("revenue", toBigDecimal(row[2]));
                    details.put("commission", toBigDecimal(row[3]));
                    details.put("sellerPayout", toBigDecimal(row[4]));
                }
            }
        } else if ("year".equalsIgnoreCase(period)) {
            for (int i = 1; i <= 12; i++) {
                String label = "y-" + i;
                Map<String, Object> details = new HashMap<>();
                details.put("month", label);
                details.put("orderCount", 0L);
                details.put("revenue", BigDecimal.ZERO);
                details.put("commission", BigDecimal.ZERO);
                details.put("sellerPayout", BigDecimal.ZERO);
                map.put(label, details);
            }
            for (Object[] row : rows) {
                int month = ((Number) row[0]).intValue();
                String label = "y-" + month;
                Map<String, Object> details = map.get(label);
                if (details != null) {
                    details.put("orderCount", ((Number) row[1]).longValue());
                    details.put("revenue", toBigDecimal(row[2]));
                    details.put("commission", toBigDecimal(row[3]));
                    details.put("sellerPayout", toBigDecimal(row[4]));
                }
            }
        } else {
            LocalDateTime start = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            int daysInMonth = start.toLocalDate().lengthOfMonth();
            for (int i = 1; i <= daysInMonth; i++) {
                String label = "m-" + i;
                Map<String, Object> details = new HashMap<>();
                details.put("month", label);
                details.put("orderCount", 0L);
                details.put("revenue", BigDecimal.ZERO);
                details.put("commission", BigDecimal.ZERO);
                details.put("sellerPayout", BigDecimal.ZERO);
                map.put(label, details);
            }
            for (Object[] row : rows) {
                int day = ((Number) row[0]).intValue();
                String label = "m-" + day;
                Map<String, Object> details = map.get(label);
                if (details != null) {
                    details.put("orderCount", ((Number) row[1]).longValue());
                    details.put("revenue", toBigDecimal(row[2]));
                    details.put("commission", toBigDecimal(row[3]));
                    details.put("sellerPayout", toBigDecimal(row[4]));
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    private BigDecimal toBigDecimal(Object obj) {
        if (obj == null)
            return BigDecimal.ZERO;
        if (obj instanceof BigDecimal)
            return (BigDecimal) obj;
        if (obj instanceof Number)
            return new BigDecimal(obj.toString());
        return BigDecimal.ZERO;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShopOrderResponse> getAllAdminOrders(String keyword, ShopOrderStatus status, Pageable pageable) {
        Page<ShopOrder> pageData = shopOrderRepository.findAdminOrdersFiltered(keyword, status, pageable);
        return pageData.map(so -> orderMapper.mapShopOrderToResponse(so, calculateRefundStatusForShopOrder(so)));
    }

    @Override
    @Transactional
    public ShopOrderResponse adminCancelShopOrder(Long shopOrderId, String cancelReason) {
        ShopOrder shopOrder = shopOrderRepository.findById(shopOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng"));

        if (shopOrder.getStatus() == ShopOrderStatus.COMPLETED || shopOrder.getStatus() == ShopOrderStatus.CANCELLED) {
            throw new IllegalArgumentException("Không thể huỷ đơn hàng ở trạng thái này");
        }

        String oldStatus = shopOrder.getStatus().name();
        shopOrder.setStatus(ShopOrderStatus.CANCELLED);
        shopOrder.setCancelReason(cancelReason);
        ShopOrder saved = shopOrderRepository.save(shopOrder);

        boolean refundSuccess = processRefundIfVnpay(saved);
        restoreStock(saved);

        // Gửi thông báo cho khách hàng
        String notifTitle = "Đơn hàng đã bị hủy";
        String notifContent = String.format("Đơn hàng #%s của bạn từ gian hàng %s đã bị Quản trị viên hủy. Lý do: %s",
                saved.getOrder().getOrderId(),
                saved.getShop().getShopName(),
                cancelReason != null ? cancelReason : "Không có lý do");
        Notification notification = Notification.builder()
                .user(saved.getOrder().getUser())
                .title(notifTitle)
                .content(notifContent)
                .isRead(false)
                .build();
        notificationRepository.save(notification);

        OrderStatusHistory history = OrderStatusHistory.builder()
                .shopOrder(saved)
                .oldStatus(oldStatus)
                .newStatus(ShopOrderStatus.CANCELLED.name())
                .build();
        orderStatusHistoryRepository.save(history);

        Order parentOrder = shopOrder.getOrder();
        boolean allFinished = parentOrder.getShopOrders().stream()
                .allMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED
                        || so.getStatus() == ShopOrderStatus.CANCELLED);

        if (allFinished) {
            boolean hasCompleted = parentOrder.getShopOrders().stream()
                    .anyMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED);
            if (hasCompleted) {
                parentOrder.setOrderStatus(OrderStatus.COMPLETED);
            } else {
                parentOrder.setOrderStatus(OrderStatus.CANCELLED);
            }
            orderRepository.save(parentOrder);
        }

        String refundStatus = calculateRefundStatusForShopOrder(saved);
        ShopOrderResponse response = orderMapper.mapShopOrderToResponse(saved, refundStatus);
        if (!refundSuccess) {
            response.setWarningMessage(
                    "Đã huỷ đơn thành công. LƯU Ý: Hoàn tiền VNPAY tự động thất bại! Admin vui lòng đối soát với VNPAY và chuyển khoản thủ công cho khách hàng.");
        }
        return response;
    }

    @Override
    @Transactional
    public ShopOrderResponse cancelCustomerShopOrder(Integer userId, Long shopOrderId, String cancelReason) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        ShopOrder shopOrder = shopOrderRepository.findById(shopOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kiện hàng"));

        if (!shopOrder.getOrder().getUser().getUserId().equals(userId)) {
            throw new IllegalArgumentException("Đơn hàng không thuộc về tài khoản của bạn");
        }

        if (shopOrder.getStatus() != ShopOrderStatus.UNPAID && shopOrder.getStatus() != ShopOrderStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Bạn chỉ có thể hủy kiện hàng khi đang ở trạng thái Chờ thanh toán hoặc Chờ xác nhận");
        }

        String oldStatus = shopOrder.getStatus().name();
        shopOrder.setStatus(ShopOrderStatus.CANCELLED);
        String finalReason = (cancelReason != null && !cancelReason.trim().isEmpty())
                ? cancelReason
                : "Người mua chủ động hủy đơn";
        shopOrder.setCancelReason(finalReason);
        ShopOrder saved = shopOrderRepository.save(shopOrder);

        boolean refundSuccess = processRefundIfVnpay(saved);
        restoreStock(saved);

        String notifTitle = "Đơn hàng đã bị người mua hủy";
        String notifContent = String.format("Khách hàng %s đã hủy kiện hàng #%s thuộc đơn hàng #%s. Lý do: %s",
                user.getFullName() != null ? user.getFullName() : user.getEmail(),
                saved.getShopOrderId(),
                saved.getOrder().getOrderId(),
                finalReason);
        Notification notification = Notification.builder()
                .user(saved.getShop().getUser())
                .title(notifTitle)
                .content(notifContent)
                .isRead(false)
                .build();
        notificationRepository.save(notification);

        OrderStatusHistory history = OrderStatusHistory.builder()
                .shopOrder(saved)
                .oldStatus(oldStatus)
                .newStatus(ShopOrderStatus.CANCELLED.name())
                .updatedBy(user)
                .build();
        orderStatusHistoryRepository.save(history);

        Order parentOrder = shopOrder.getOrder();
        boolean allFinished = parentOrder.getShopOrders().stream()
                .allMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED
                        || so.getStatus() == ShopOrderStatus.CANCELLED);

        if (allFinished) {
            boolean hasCompleted = parentOrder.getShopOrders().stream()
                    .anyMatch(so -> so.getStatus() == ShopOrderStatus.COMPLETED);
            if (hasCompleted) {
                parentOrder.setOrderStatus(OrderStatus.COMPLETED);
            } else {
                parentOrder.setOrderStatus(OrderStatus.CANCELLED);
            }
            orderRepository.save(parentOrder);
        }

        String refundStatus = calculateRefundStatusForShopOrder(saved);
        ShopOrderResponse response = orderMapper.mapShopOrderToResponse(saved, refundStatus);
        if (!refundSuccess) {
            response.setWarningMessage(
                    "Đã hủy đơn thành công. LƯU Ý: Hoàn tiền VNPAY tự động thất bại! Vui lòng liên hệ Admin để được hỗ trợ đối soát hoàn tiền.");
        }
        return response;
    }

    private boolean processRefundIfVnpay(ShopOrder shopOrder) {
        Order parentOrder = shopOrder.getOrder();
        if (parentOrder.getPaymentMethod() == PaymentMethod.VNPAY) {
            java.util.Optional<Payment> paymentOpt = paymentRepository.findByOrder(parentOrder);
            if (paymentOpt.isPresent()) {
                Payment payment = paymentOpt.get();
                if ("PAID".equals(payment.getPaymentStatus())) {
                    ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder
                            .getRequestAttributes();
                    String ipAddress = "127.0.0.1";
                    if (attrs != null) {
                        HttpServletRequest request = attrs.getRequest();
                        ipAddress = VNPayConfig.getIpAddress(request);
                    }
                    String requestedBy = "ADMIN/SELLER";

                    BigDecimal originalTotal = parentOrder.getTotalAmount()
                            .add(parentOrder.getDiscountAmount() != null ? parentOrder.getDiscountAmount()
                                    : BigDecimal.ZERO);
                    BigDecimal discountProportion = BigDecimal.ZERO;
                    if (originalTotal.compareTo(BigDecimal.ZERO) > 0 && parentOrder.getDiscountAmount() != null) {
                        discountProportion = shopOrder.getSubtotalAmount()
                                .divide(originalTotal, 4, RoundingMode.HALF_UP)
                                .multiply(parentOrder.getDiscountAmount());
                    }
                    BigDecimal actualRefundAmount = shopOrder.getSubtotalAmount().subtract(discountProportion)
                            .setScale(0, java.math.RoundingMode.HALF_UP).max(BigDecimal.ZERO);

                    boolean refundSuccess = vnPayService.refundPayment(payment, actualRefundAmount, ipAddress,
                            requestedBy);
                    if (!refundSuccess) {
                        log.warn("Hoàn tiền VNPAY có thể đã thất bại hoặc yêu cầu xử lý thủ công cho đơn hàng {}",
                                parentOrder.getOrderId());
                        return false;
                    }
                    return true;
                }
            }
        }
        return true;
    }

    private void restoreStock(ShopOrder shopOrder) {
        for (OrderItem item : shopOrder.getOrderItems()) {
            Product product = item.getProduct();
            ProductVariant variant = item.getVariant();
            int quantity = item.getQuantity();
            if (variant != null) {
                int oldStock = variant.getStockQuantity();
                variant.setStockQuantity(oldStock + quantity);
                productVariantRepository.save(variant);
            } else {
                int oldStock = product.getStockQuantity();
                product.setStockQuantity(oldStock + quantity);
                productRepository.save(product);
            }
        }
    }

    private String calculateRefundStatusForShopOrder(ShopOrder shopOrder) {
        if (shopOrder == null || shopOrder.getOrder() == null || shopOrder.getStatus() != ShopOrderStatus.CANCELLED) {
            return null;
        }

        Order parentOrder = shopOrder.getOrder();
        if (parentOrder.getPaymentMethod() != PaymentMethod.VNPAY) {
            return null;
        }

        java.util.Optional<Payment> paymentOpt = paymentRepository.findByOrder(parentOrder);
        if (paymentOpt.isEmpty() || !"PAID".equalsIgnoreCase(paymentOpt.get().getPaymentStatus())) {
            return null;
        }

        List<PaymentTransaction> txs = paymentOpt.get().getTransactions();
        if (txs == null || txs.isEmpty()) {
            return "PROCESSING";
        }

        BigDecimal originalTotal = parentOrder.getTotalAmount()
                .add(parentOrder.getDiscountAmount() != null ? parentOrder.getDiscountAmount() : BigDecimal.ZERO);
        BigDecimal discountProportion = BigDecimal.ZERO;
        if (originalTotal.compareTo(BigDecimal.ZERO) > 0 && parentOrder.getDiscountAmount() != null) {
            discountProportion = shopOrder.getSubtotalAmount()
                    .divide(originalTotal, 4, RoundingMode.HALF_UP)
                    .multiply(parentOrder.getDiscountAmount());
        }
        BigDecimal expectedRefundAmount = shopOrder.getSubtotalAmount()
                .subtract(discountProportion)
                .setScale(0, RoundingMode.HALF_UP)
                .max(BigDecimal.ZERO);

        java.util.Optional<PaymentTransaction> matchingTx = txs.stream()
                .filter(t -> t.getTransactionStatus() != null && t.getTransactionStatus().startsWith("HOAN_TIEN_"))
                .filter(t -> t.getAmount() != null
                        && t.getAmount().setScale(0, RoundingMode.HALF_UP).compareTo(expectedRefundAmount) == 0)
                .max((t1, t2) -> t1.getCreatedAt().compareTo(t2.getCreatedAt()));

        if (matchingTx.isPresent()) {
            String status = matchingTx.get().getTransactionStatus();
            if ("HOAN_TIEN_THANH_CONG".equalsIgnoreCase(status))
                return "SUCCESS";
            if ("HOAN_TIEN_THAT_BAI".equalsIgnoreCase(status))
                return "FAILED";
        }

        if (parentOrder.getShopOrders() != null && parentOrder.getShopOrders().size() == 1) {
            java.util.Optional<PaymentTransaction> latestTx = txs.stream()
                    .filter(t -> t.getTransactionStatus() != null && t.getTransactionStatus().startsWith("HOAN_TIEN_"))
                    .max((t1, t2) -> t1.getCreatedAt().compareTo(t2.getCreatedAt()));
            if (latestTx.isPresent()) {
                String status = latestTx.get().getTransactionStatus();
                if ("HOAN_TIEN_THANH_CONG".equalsIgnoreCase(status))
                    return "SUCCESS";
                if ("HOAN_TIEN_THAT_BAI".equalsIgnoreCase(status))
                    return "FAILED";
            }
        }

        return "PROCESSING";
    }

    private String calculateRefundStatusForOrder(Order parentOrder) {
        if (parentOrder == null || parentOrder.getOrderStatus() != OrderStatus.CANCELLED) {
            return null;
        }

        if (parentOrder.getPaymentMethod() != PaymentMethod.VNPAY) {
            return null;
        }

        java.util.Optional<Payment> paymentOpt = paymentRepository.findByOrder(parentOrder);
        if (paymentOpt.isPresent() && "PAID".equalsIgnoreCase(paymentOpt.get().getPaymentStatus())) {
            List<PaymentTransaction> txs = paymentOpt.get().getTransactions();
            if (txs != null) {
                boolean hasFailed = txs.stream()
                        .anyMatch(t -> "HOAN_TIEN_THAT_BAI".equalsIgnoreCase(t.getTransactionStatus()));
                boolean hasSuccess = txs.stream()
                        .anyMatch(t -> "HOAN_TIEN_THANH_CONG".equalsIgnoreCase(t.getTransactionStatus()));
                if (hasFailed)
                    return "FAILED";
                if (hasSuccess)
                    return "SUCCESS";
                return "PROCESSING";
            }
        }

        return null;
    }
}
