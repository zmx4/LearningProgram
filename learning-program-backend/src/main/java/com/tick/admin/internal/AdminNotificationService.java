package com.tick.admin.internal;

import com.tick.admin.web.AdminNotificationVO;
import com.tick.identity.api.AccountRecipients;
import com.tick.notification.api.NotificationMessage;
import com.tick.notification.api.NotificationWriter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@PreAuthorize("hasRole('admin')")
public class AdminNotificationService {
    private final AccountRecipients recipients;
    private final NotificationWriter writer;

    public AdminNotificationService(AccountRecipients recipients, NotificationWriter writer) {
        this.recipients = recipients;
        this.writer = writer;
    }

    public int sendNotification(AdminNotificationVO vo) {
        List<Integer> accountIds = switch (vo.targetType()) {
            case "all" -> recipients.all();
            case "role" -> recipients.byRole(vo.targetRole());
            case "users" -> recipients.byIds(vo.userIds());
            default -> throw new IllegalArgumentException("不支持的发送范围");
        };
        if (accountIds.isEmpty()) {
            throw new IllegalArgumentException("发送范围内没有用户");
        }
        String type = vo.type() == null || vo.type().isBlank() ? "system" : vo.type().trim();
        writer.sendBatch(accountIds, new NotificationMessage(vo.title().trim(), vo.content().trim(), null, type));
        return accountIds.size();
    }
}
