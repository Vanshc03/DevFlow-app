package com.devflow.notification.repository;

import com.devflow.notification.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findTop20ByOrderByCreatedAtDesc();
    Page<Notification> findAllByOrderByCreatedAtDesc(Pageable pageable);
    long countByReadFalse();
}
