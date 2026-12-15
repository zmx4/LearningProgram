package com.tick.entity.vo.request;

import lombok.Data;

/**
 * 管理端 AI 出题请求。
 */
@Data
public class AiQuestionGenerateVO {

    /** 题型：single / multiple / blank */
    private String kind;

    /** 出题主题或参考材料 */
    private String material;

    /** 生成数量，1 到 10，默认 1 */
    private Integer count;
}
