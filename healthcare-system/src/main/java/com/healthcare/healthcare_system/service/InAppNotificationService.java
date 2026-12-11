package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.InAppNotification;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.exception.ResourceNotFoundException;
import com.healthcare.healthcare_system.repository.InAppNotificationRepository;
import com.healthcare.healthcare_system.repository.UserRepository;
import com.healthcare.healthcare_system.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InAppNotificationService {

    @Autowired
    private InAppNotificationRepository inAppNotificationRepository;

    @Autowired
    private UserRepository userRepository;

    private void validateUserOwnership(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        SecurityUtils.requireOwnerOrAdmin(user.getEmail(), "Access denied: You cannot access another user's notifications.");
    }

    public InAppNotification createNotification(Long userId, String message) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        InAppNotification notification = new InAppNotification();
        notification.setUser(user);
        notification.setMessage(message);
        return inAppNotificationRepository.save(notification);
    }

    public List<InAppNotification> getUserNotifications(Long userId) {
        validateUserOwnership(userId);
        return inAppNotificationRepository.findByUser_UserIdOrderByCreatedAtDesc(userId);
    }

    public List<InAppNotification> getUnreadNotifications(Long userId) {
        validateUserOwnership(userId);
        return inAppNotificationRepository.findByUser_UserIdAndIsReadOrderByCreatedAtDesc(userId, false);
    }

    public InAppNotification markAsRead(Long notificationId) {
        InAppNotification notification = inAppNotificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        String ownerEmail = notification.getUser() != null ? notification.getUser().getEmail() : null;
        SecurityUtils.requireOwnerOrAdmin(ownerEmail, "Access denied: You cannot modify another user's notification.");
        notification.setIsRead(true);
        return inAppNotificationRepository.save(notification);
    }

    public void markAllAsRead(Long userId) {
        validateUserOwnership(userId);
        List<InAppNotification> unread = inAppNotificationRepository.findByUser_UserIdAndIsReadOrderByCreatedAtDesc(userId, false);
        for (InAppNotification notif : unread) {
            notif.setIsRead(true);
        }
        inAppNotificationRepository.saveAll(unread);
    }
}
