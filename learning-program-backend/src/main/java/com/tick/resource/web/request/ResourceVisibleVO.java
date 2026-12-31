package com.tick.resource.web.request;

import lombok.Data;

/**
 * 修改资源是否在页面上显示的请求体。
 */
@Data
public class ResourceVisibleVO {
    private Boolean visible;
}
