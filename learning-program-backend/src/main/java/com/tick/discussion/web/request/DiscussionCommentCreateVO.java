package com.tick.discussion.web.request;

import lombok.Data;

/**
 * 发表评论的请求体。
 */
@Data
public class DiscussionCommentCreateVO {
    private String content;
}
