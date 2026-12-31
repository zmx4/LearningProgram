package com.tick.notification.web;

import java.util.List;

/**
 * 当前用户的通知列表与未读数。
 */
public record NotificationListVO(List<NotificationItemVO> items, long unreadCount) {
}
