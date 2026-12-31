package com.tick.notification.web;

import com.tick.entity.RestBean;
import com.tick.notification.internal.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 站内通知接口：当前用户的通知列表、单条已读与全部已读。
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public RestBean<NotificationListVO> list(@RequestAttribute("id") Integer accountId) {
        List<NotificationItemVO> notifications = notificationService.findByAccountId(accountId).stream()
                .map(NotificationItemVO::from)
                .toList();
        long unreadCount = notifications.stream()
                .filter(notification -> !Boolean.TRUE.equals(notification.read()))
                .count();
        return RestBean.success(new NotificationListVO(notifications, unreadCount));
    }

    @GetMapping("/unread-count")
    public RestBean<Map<String, Long>> unreadCount(@RequestAttribute("id") Integer accountId) {
        return RestBean.success(Map.of("count", notificationService.countUnread(accountId)));
    }

    @PostMapping("/{id}/read")
    public RestBean<Void> markRead(@PathVariable Integer id,
                                   @RequestAttribute("id") Integer accountId) {
        if (!notificationService.markRead(accountId, id)) {
            return RestBean.failure(404, "通知不存在");
        }
        return RestBean.success();
    }

    @PostMapping("/read-all")
    public RestBean<Void> markAllRead(@RequestAttribute("id") Integer accountId) {
        notificationService.markAllRead(accountId);
        return RestBean.success();
    }
}
