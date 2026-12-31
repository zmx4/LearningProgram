package com.tick.ranking.web;

import com.tick.ranking.internal.LeaderboardService;
import com.tick.ranking.web.response.LeaderboardVO;
import com.tick.web.RestBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 排行榜接口：登录后即可查看。榜单是累计口径（总榜）。
 */
@RestController
public class LeaderboardController {
    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    /** 可选的排序维度，前端据此渲染切换标签，避免把维度写死在前端。 */
    @GetMapping("/api/leaderboard/metrics")
    public RestBean<List<Map<String, String>>> metrics() {
        return RestBean.success(leaderboardService.listMetrics());
    }

    /**
     * @param metric 维度，缺省 points；可选值见 /api/leaderboard/metrics
     * @param limit  榜单条数上限，缺省 20，最大 100
     */
    @GetMapping("/api/leaderboard")
    public RestBean<LeaderboardVO> leaderboard(
            @RequestParam(required = false, defaultValue = "points") String metric,
            @RequestParam(required = false) Integer limit,
            @RequestAttribute("id") Integer accountId) {
        return RestBean.success(leaderboardService.getLeaderboard(accountId, metric, limit));
    }

    @GetMapping("/api/groups/{id}/leaderboard")
    public RestBean<LeaderboardVO> groupLeaderboard(
            @PathVariable Integer id,
            @RequestParam(required = false, defaultValue = "points") String metric,
            @RequestParam(required = false) Integer limit,
            @RequestAttribute("id") Integer accountId) {
        LeaderboardVO board = leaderboardService.getGroupLeaderboard(accountId, id, metric, limit);
        return board == null
                ? RestBean.failure(404, "小组不存在或你不是小组成员")
                : RestBean.success(board);
    }
}
