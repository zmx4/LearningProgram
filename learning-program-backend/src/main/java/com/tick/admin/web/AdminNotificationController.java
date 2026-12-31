package com.tick.admin.web;

import com.tick.admin.internal.AdminNotificationService;
import com.tick.entity.RestBean;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@PreAuthorize("hasRole('admin')")
@RestController
@RequestMapping("/api/admin")
public class AdminNotificationController {
    private final AdminNotificationService service;

    public AdminNotificationController(AdminNotificationService service) {
        this.service = service;
    }

    @PostMapping("/notifications")
    public RestBean<Map<String, Integer>> sendNotification(@Valid @RequestBody AdminNotificationVO vo) {
        return RestBean.success(Map.of("sentCount", service.sendNotification(vo)));
    }
}
