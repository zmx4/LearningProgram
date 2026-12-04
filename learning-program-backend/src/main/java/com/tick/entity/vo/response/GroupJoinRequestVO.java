package com.tick.entity.vo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 待组长处理的入组申请。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupJoinRequestVO {
    private Integer id;
    private Integer accountId;
    private String username;
    private String avatar;
    private LocalDateTime createdAt;
}
