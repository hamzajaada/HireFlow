package com.hireflow.notification.repository;

import com.hireflow.notification.entite.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByApplicationIdAndType(Long applicationId, com.hireflow.notification.enums.TypeNotification type);

    List<Notification> findAllByOrderByIdDesc();

    List<Notification> findByDestinataireIgnoreCaseOrderByIdDesc(String destinataire);
}
