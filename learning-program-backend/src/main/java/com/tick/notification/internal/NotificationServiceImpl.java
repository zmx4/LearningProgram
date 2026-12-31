package com.tick.notification.internal;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.tick.notification.api.NotificationMessage;
import com.tick.notification.api.NotificationWriter;
import com.tick.notification.internal.persistence.Notification;
import com.tick.notification.internal.persistence.NotificationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/**
 * 站内通知服务实现。
 */
@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification>
        implements NotificationService, NotificationWriter {

    @Override
    public List<Notification> findByAccountId(Integer accountId) {
        return query()
                .eq("account_id", accountId)
                .orderByDesc("created_at")
                .list();
    }

    @Override
    public void send(Integer accountId, NotificationMessage message) {
        if (!save(unread(accountId, message))) {
            throw new IllegalStateException("通知写入失败");
        }
    }

    @Override
    @Transactional
    public void sendBatch(List<Integer> accountIds, NotificationMessage message) {
        if (accountIds.isEmpty()) return;
        List<Notification> notifications = accountIds.stream().map(id -> unread(id, message)).toList();
        if (!saveBatch(notifications)) {
            throw new IllegalStateException("批量通知写入失败");
        }
    }

    private static Notification unread(Integer accountId, NotificationMessage message) {
        return new Notification(null, accountId, message.title(), message.content(),
                message.link(), message.type(), false, new Date());
    }

    @Override
    public long countUnread(Integer accountId) {
        Long count = query().eq("account_id", accountId)
                .eq("is_read", false)
                .count();
        return count == null ? 0 : count;
    }

    @Override
    public boolean markRead(Integer accountId, Integer notificationId) {
        return update()
                .eq("id", notificationId)
                .eq("account_id", accountId)
                .set("is_read", true)
                .update();
    }

    @Override
    public boolean markAllRead(Integer accountId) {
        return update()
                .eq("account_id", accountId)
                .eq("is_read", false)
                .set("is_read", true)
                .update();
    }
}
