package com.tick.assessment.web.request;

import com.tick.assessment.internal.persistence.KnowledgeTestAnswer;
import lombok.Data;

import java.util.List;

/**
 * 前端提交的知识测试结果。得分、错误数由服务端计算。
 */
@Data
public class KnowledgeTestResultVO {
    private Integer typeId;
    private Integer setId;
    private Integer totalCount;
    private Integer correctCount;
    private Integer durationSeconds;
    private List<KnowledgeTestAnswer> detail;
}
