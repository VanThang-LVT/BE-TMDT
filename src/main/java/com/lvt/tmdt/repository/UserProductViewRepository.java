package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.UserProductView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProductViewRepository extends JpaRepository<UserProductView, Long> {
    Optional<UserProductView> findFirstByUser_UserIdAndProduct_ProductId(Integer userId, Integer productId);
    Page<UserProductView> findByUser_UserIdOrderByViewedAtDesc(Integer userId, Pageable pageable);
}
