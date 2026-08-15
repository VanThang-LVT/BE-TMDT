package com.lvt.tmdt.repository;

import com.lvt.tmdt.entity.Notification;
import com.lvt.tmdt.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {
    List<Notification> findByUserOrderByCreatedAtDesc(User user);
    long countByUserAndIsReadFalse(User user);

    @Query("SELECT COUNT(n) > 0 FROM Notification n WHERE n.user = :user AND n.title = :title AND n.content LIKE CONCAT('%', :keyword, '%') AND n.createdAt >= :afterTime")
    boolean existsLowStockNotificationRecent(
            @Param("user") User user,
            @Param("title") String title,
            @Param("keyword") String keyword,
            @Param("afterTime") LocalDateTime afterTime
    );
}

