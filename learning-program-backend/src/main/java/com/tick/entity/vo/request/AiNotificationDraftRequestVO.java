package com.tick.entity.vo.request;

import lombok.Data;

/**
 * 管理端 AI 生成通知文案请求。
 */
@Data
public class AiNotificationDraftRequestVO {

    /** 通知目的或要点 */
    private String purpose;

    /** 发送对象描述，可选 */
    private String audience;
}
