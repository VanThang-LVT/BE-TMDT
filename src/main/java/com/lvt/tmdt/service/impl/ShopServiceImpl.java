package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.request.ShopApprovalRequest;
import com.lvt.tmdt.dto.request.ShopRegistrationRequest;
import com.lvt.tmdt.dto.response.ShopResponse;
import com.lvt.tmdt.entity.Role;
import com.lvt.tmdt.entity.Shop;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.ShopStatus;
import com.lvt.tmdt.repository.RoleRepository;
import com.lvt.tmdt.repository.ShopRepository;
import com.lvt.tmdt.repository.UserRepository;
import com.lvt.tmdt.repository.ProductRepository;
import com.lvt.tmdt.repository.ReviewRepository;
import com.lvt.tmdt.service.intf.ShopService;
import com.lvt.tmdt.service.intf.NotificationService;
import com.lvt.tmdt.service.intf.EmailService;
import com.lvt.tmdt.mapper.ShopMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.stream.Collectors;

import static java.util.concurrent.CompletableFuture.runAsync;

@Service
public class ShopServiceImpl implements ShopService {

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private NotificationService notificationService;
    
    @Autowired
    private EmailService emailService;

    @Autowired
    private ShopMapper shopMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Override
    @Transactional
    public ShopResponse registerShop(String email, ShopRegistrationRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Người dùng không tồn tại"));

        Shop shop = shopRepository.findByUser(user).orElse(null);

        if (shop != null) {
            if (shop.getStatus() == ShopStatus.PENDING) {
                throw new RuntimeException("Bạn đã gửi yêu cầu đăng ký gian hàng trước đó, đang chờ duyệt.");
            }
            if (shop.getStatus() == ShopStatus.ACTIVE) {
                throw new RuntimeException("Gian hàng của bạn đã được duyệt và đang hoạt động.");
            }

            shopMapper.updateEntityFromRequest(shop, request);
        } else {
            shop = shopMapper.mapToEntity(request, user);
        }

        Shop saved = shopRepository.save(shop);

        notificationService.sendToAllAdmins(
                "Yêu cầu mở gian hàng mới",
                "Người dùng " + user.getFullName() + " vừa gửi yêu cầu đăng ký gian hàng: " + request.getShopName()
        );
        
        return shopMapper.mapToResponse(saved);
    }

    @Override
    public List<ShopResponse> getAllShops(ShopStatus status) {
        List<Shop> list;
        if (status != null) {
            list = shopRepository.findByStatus(status);
        } else {
            list = shopRepository.findAll();
        }
        return list.stream().map(shopMapper::mapToResponse).collect(Collectors.toList());
    }

    @Override
    public ShopResponse getShopById(Integer id) {
        Shop shop = shopRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cửa hàng"));
        ShopResponse response = shopMapper.mapToResponse(shop);
        
        Integer totalProducts = productRepository.countByShop_ShopId(shop.getShopId());
        Double avgRating = reviewRepository.getAverageRatingByShopId(shop.getShopId());
        
        response.setTotalProducts(totalProducts != null ? totalProducts : 0);
        response.setAverageRating(avgRating != null ? Math.round(avgRating * 10.0) / 10.0 : 0.0);
        
        return response;
    }

    @Override
    public ShopResponse getMyShop(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Người dùng không tồn tại"));
        
        Shop shop = shopRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Bạn chưa đăng ký gian hàng nào."));
                
        return shopMapper.mapToResponse(shop);
    }
    @Override
    @Transactional
    public ShopResponse approveOrRejectShop(Integer id, ShopApprovalRequest request) {
        Shop shop = shopRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy gian hàng"));

        if (shop.getStatus() != ShopStatus.PENDING) {
            throw new RuntimeException("Yêu cầu này đã được xử lý.");
        }

        shop.setStatus(request.getStatus());
        User shopOwner = shop.getUser();

        if (request.getStatus() == ShopStatus.REJECTED) {
            shop.setRejectReason(request.getReason());
            notificationService.createNotification(
                    shopOwner,
                    "Yêu cầu mở gian hàng bị từ chối",
                    "Yêu cầu đăng ký gian hàng '" + shop.getShopName() + "' của bạn đã bị từ chối. Lý do: " + request.getReason()
            );
        } else if (request.getStatus() == ShopStatus.ACTIVE) {
            shop.setRejectReason(null);
            Role sellerRole = roleRepository.findByRoleName("SELLER")
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy quyền SELLER trong hệ thống"));

            shopOwner.getRoles().clear();
            shopOwner.getRoles().add(sellerRole);
            
            userRepository.save(shopOwner);
            
            notificationService.createNotification(
                    shopOwner,
                    "Gian hàng đã được duyệt",
                    "Chúc mừng! Gian hàng '" + shop.getShopName() + "' của bạn đã được duyệt. Hãy đăng nhập lại để bắt đầu bán hàng."
            );
        }

        Shop saved = shopRepository.save(shop);
        return shopMapper.mapToResponse(saved);
    }

    @Override
    public Page<ShopResponse> searchShops(String keyword, ShopStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        Page<Shop> shops = shopRepository.findShopsByKeywordAndStatus(
                (keyword == null || keyword.trim().isEmpty()) ? null : keyword.trim(), 
                status, 
                pageable);

        return shops.map(shop -> {
            ShopResponse response = shopMapper.mapToResponse(shop);
            Integer totalProducts = productRepository.countByShop_ShopId(shop.getShopId());
            Double avgRating = reviewRepository.getAverageRatingByShopId(shop.getShopId());
            
            response.setTotalProducts(totalProducts != null ? totalProducts : 0);
            response.setAverageRating(avgRating != null ? Math.round(avgRating * 10.0) / 10.0 : 0.0);
            return response;
        });
    }

    @Override
    @Transactional
    public ShopResponse updateShopStatus(Integer shopId, ShopStatus newStatus) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy gian hàng"));

        shop.setStatus(newStatus);
        
        if (newStatus == ShopStatus.ACTIVE) {
            Role sellerRole = roleRepository.findByRoleName("SELLER")
                    .orElseThrow(() -> new RuntimeException("Lỗi: Không tìm thấy vai trò SELLER."));
            User owner = shop.getUser();
            if (!owner.getRoles().contains(sellerRole)) {
                owner.getRoles().add(sellerRole);
                userRepository.save(owner);
            }
        } else if (newStatus == ShopStatus.LOCKED) {
            Role sellerRole = roleRepository.findByRoleName("SELLER")
                    .orElseThrow(() -> new RuntimeException("Lỗi: Không tìm thấy vai trò SELLER."));
            User owner = shop.getUser();
            if (owner.getRoles().contains(sellerRole)) {
                owner.getRoles().remove(sellerRole);
                userRepository.save(owner);
            }
            
            String subject = "Cảnh báo: Gian hàng của bạn đã bị đình chỉ hoạt động";
            String content = "Kính gửi " + shop.getUser().getFullName() + ",\n\n"
                    + "Gian hàng '" + shop.getShopName() + "' của bạn đã bị đình chỉ hoạt động do vi phạm nghiêm trọng chính sách của sàn thương mại điện tử.\n"
                    + "Toàn bộ sản phẩm của bạn đã bị ẩn khỏi hệ thống.\n\n"
                    + "Vui lòng liên hệ với Ban Quản Trị để biết thêm chi tiết và giải quyết.\n"
                    + "Trân trọng.";
            
            notificationService.createNotification(shop.getUser(), subject, content);

            runAsync(() -> {
                try {
                    emailService.sendEmail(shop.getUser().getEmail(), subject, content);
                } catch (Exception e) {
                    System.out.println("Lỗi khi gửi email cảnh cáo đình chỉ shop: " + e.getMessage());
                }
            });
        }
        Shop savedShop = shopRepository.save(shop);
        return shopMapper.mapToResponse(savedShop);
    }
}
