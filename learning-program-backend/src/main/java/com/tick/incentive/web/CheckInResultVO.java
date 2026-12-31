package com.tick.incentive.web;

import com.tick.incentive.internal.persistence.CheckInRecord;

import java.time.LocalDate;

public record CheckInResultVO(Integer id, Integer accountId, LocalDate checkinDate, Integer points, Integer streak) {
    static CheckInResultVO from(CheckInRecord record) {
        if (record == null) return null;
        return new CheckInResultVO(record.getId(), record.getAccountId(), record.getCheckinDate(),
                record.getPoints(), record.getStreak());
    }
}
