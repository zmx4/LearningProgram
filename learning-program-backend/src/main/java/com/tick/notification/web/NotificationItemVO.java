package com.tick.notification.web;

import com.tick.notification.internal.persistence.Notification;

import java.util.Date;

public record NotificationItemVO(Integer id, Integer accountId, String title, String content,
                                 String link, String type, Boolean read, Date createdAt) {
    static NotificationItemVO from(Notification item) {
        return new NotificationItemVO(item.getId(), item.getAccountId(), item.getTitle(), item.getContent(),
                item.getLink(), item.getType(), item.getReadStatus(), item.getCreatedAt());
    }
}
