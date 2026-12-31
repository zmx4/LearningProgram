package com.tick.notification.api;

import java.util.List;

/** 同步发送站内通知，参与调用方的事务。 */
public interface NotificationWriter {
    void send(Integer accountId, NotificationMessage message);

    void sendBatch(List<Integer> accountIds, NotificationMessage message);
}
