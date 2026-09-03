package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.request.VoucherRequest;
import com.lvt.tmdt.dto.response.VoucherResponse;
import com.lvt.tmdt.entity.Voucher;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.DiscountType;
import com.lvt.tmdt.mapper.VoucherMapper;
import com.lvt.tmdt.repository.UserRepository;
import com.lvt.tmdt.repository.VoucherRepository;
import com.lvt.tmdt.repository.VoucherUsageRepository;
import com.lvt.tmdt.service.intf.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class VoucherServiceImpl implements VoucherService {

    private final VoucherRepository voucherRepository;
    private final UserRepository userRepository;
    private final VoucherMapper voucherMapper;
    private final VoucherUsageRepository voucherUsageRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<VoucherResponse> getAll(String keyword, Pageable pageable) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return voucherRepository.findByVoucherCodeContainingIgnoreCaseOrVoucherNameContainingIgnoreCase(
                    keyword.trim(), keyword.trim(), pageable).map(voucherMapper::mapToResponse);
        }
        return voucherRepository.findAll(pageable).map(voucherMapper::mapToResponse);
    }

    @Override
    @Transactional
    public VoucherResponse create(Integer adminId, VoucherRequest request) {
        if (voucherRepository.existsByVoucherCode(request.getVoucherCode().toUpperCase())) {
            throw new IllegalArgumentException("Mã voucher đã tồn tại");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau ngày bắt đầu");
        }

        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        Voucher voucher = voucherMapper.mapToEntity(request, admin);

        return voucherMapper.mapToResponse(voucherRepository.save(voucher));
    }

    @Override
    @Transactional
    public VoucherResponse update(Integer adminId, Integer voucherId, VoucherRequest request) {
        Voucher voucher = voucherRepository.findById(voucherId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy voucher"));

        if (!voucher.getVoucherCode().equalsIgnoreCase(request.getVoucherCode())) {
            if (voucherRepository.existsByVoucherCode(request.getVoucherCode().toUpperCase())) {
                throw new IllegalArgumentException("Mã voucher đã tồn tại");
            }
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau ngày bắt đầu");
        }

        voucherMapper.updateEntityFromRequest(voucher, request);

        return voucherMapper.mapToResponse(voucherRepository.save(voucher));
    }

    @Override
    @Transactional
    public void delete(Integer voucherId) {
        Voucher voucher = voucherRepository.findById(voucherId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy voucher"));
        voucherRepository.delete(voucher);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Voucher> findBestVoucher(BigDecimal orderAmount, Integer userId) {
        List<Voucher> applicable = voucherRepository.findApplicableVouchers(orderAmount, LocalDateTime.now());
        if (applicable.isEmpty())
            return Optional.empty();
        return applicable.stream()
                .filter(v -> userId == null || !voucherUsageRepository
                        .existsByVoucher_VoucherIdAndUser_UserId(v.getVoucherId(), userId))
                .max((a, b) -> calculateDiscount(a, orderAmount).compareTo(calculateDiscount(b, orderAmount)));
    }

    @Override
    public BigDecimal calculateDiscount(Voucher voucher, BigDecimal orderAmount) {
        if (voucher == null || orderAmount == null)
            return BigDecimal.ZERO;

        BigDecimal discount;
        if (voucher.getDiscountType() == DiscountType.PERCENTAGE) {
            discount = orderAmount.multiply(voucher.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            if (voucher.getMaxDiscountAmount() != null) {
                discount = discount.min(voucher.getMaxDiscountAmount());
            }
        } else {
            discount = voucher.getDiscountValue();
        }
        return discount.min(orderAmount).setScale(0, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(readOnly = true)
    public VoucherResponse previewBestVoucher(BigDecimal orderAmount, Integer userId) {
        Optional<Voucher> best = findBestVoucher(orderAmount, userId);
        if (best.isEmpty()) return null;

        Voucher voucher = best.get();
        BigDecimal discount = calculateDiscount(voucher, orderAmount);
        BigDecimal finalAmount = orderAmount.subtract(discount).max(BigDecimal.ZERO);

        VoucherResponse response = voucherMapper.mapToResponse(voucher);
        response.setDiscountAmount(discount);
        response.setFinalAmount(finalAmount);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VoucherResponse> getAvailableVouchers(BigDecimal orderAmount, Integer userId) {
        List<Voucher> applicable = voucherRepository.findApplicableVouchers(orderAmount, LocalDateTime.now());
        return applicable.stream()
                .filter(v -> userId == null || !voucherUsageRepository
                        .existsByVoucher_VoucherIdAndUser_UserId(v.getVoucherId(), userId))
                .map(v -> {
                    VoucherResponse response = voucherMapper.mapToResponse(v);
                    response.setDiscountAmount(calculateDiscount(v, orderAmount));
                    return response;
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VoucherResponse> getUsedVouchers(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        return voucherUsageRepository.findDistinctVouchersByUserId(userId)
                .stream()
                .map(voucherMapper::mapToResponse)
                .toList();
    }
}




