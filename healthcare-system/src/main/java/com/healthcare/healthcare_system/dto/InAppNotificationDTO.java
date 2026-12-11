package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.InAppNotification;
import java.time.LocalDateTime;

public class InAppNotificationDTO {
    private Long notificationId;
    private String message;
    private Boolean isRead;
    private LocalDateTime createdAt;
    private Long userId;

    public InAppNotificationDTO() {}

    public static InAppNotificationDTO fromEntity(InAppNotification n) {
        if (n == null) return null;
        InAppNotificationDTO dto = new InAppNotificationDTO();
        dto.setNotificationId(n.getNotificationId());
        dto.setMessage(n.getMessage());
        dto.setIsRead(n.getIsRead());
        dto.setCreatedAt(n.getCreatedAt());
        dto.setUserId(n.getUser() != null ? n.getUser().getUserId() : null);
        return dto;
    }

    public Long getNotificationId() { return notificationId; }
    public void setNotificationId(Long notificationId) { this.notificationId = notificationId; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Boolean getIsRead() { return isRead; }
    public void setIsRead(Boolean isRead) { this.isRead = isRead; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
}
