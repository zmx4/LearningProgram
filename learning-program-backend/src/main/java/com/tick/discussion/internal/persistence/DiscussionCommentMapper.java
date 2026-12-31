package com.tick.discussion.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.discussion.internal.persistence.DiscussionComment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DiscussionCommentMapper extends BaseMapper<DiscussionComment> {
}
