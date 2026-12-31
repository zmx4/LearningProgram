package com.tick.identity.internal;

import com.tick.identity.web.request.AdminBatchCreateVO;
import com.tick.identity.web.response.BatchCreateResultVO;

/**
 * 管理员批量建号。
 */
public interface AccountBatchService {
    /**
     * 批量创建账号，允许部分成功，逐条返回失败原因。
     */
    BatchCreateResultVO createAccounts(AdminBatchCreateVO vo);
}
