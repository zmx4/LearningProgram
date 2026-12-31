package com.tick.notification.api;

/** 站内通知内容。没有跳转目标时 link 为 null。 */
public record NotificationMessage(String title, String content, String link, String type) {
}
