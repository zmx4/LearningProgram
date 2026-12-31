package com.tick.incentive.internal;

import com.tick.incentive.api.AccountPointsService;
import com.tick.incentive.internal.persistence.AccountPointsMapper;
import org.springframework.stereotype.Service;

/**
 * 积分总账服务实现。
 */
@Service
public class AccountPointsServiceImpl implements AccountPointsService {
    private final AccountPointsMapper accountPointsMapper;

    public AccountPointsServiceImpl(AccountPointsMapper accountPointsMapper) {
        this.accountPointsMapper = accountPointsMapper;
    }

    @Override
    public int getTotalPoints(Integer accountId) {
        Integer points = accountPointsMapper.findTotalPoints(accountId);
        return points == null ? 0 : points;
    }

    @Override
    public void addPoints(Integer accountId, int points) {
        if (points <= 0) {
            throw new IllegalArgumentException("积分必须为正数");
        }
        accountPointsMapper.addPoints(accountId, points);
    }
}
