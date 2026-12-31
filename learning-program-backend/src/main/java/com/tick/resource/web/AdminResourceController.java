package com.tick.resource.web;

import com.tick.entity.RestBean;
import com.tick.resource.web.request.ResourceVisibleVO;
import com.tick.resource.web.response.ResourceVO;
import com.tick.resource.web.response.StorageStatusVO;
import com.tick.resource.internal.LearningResourceService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 学习资源的管理接口。挂在 /api/admin 下，由 SecurityConfiguration 限定为 admin 角色。
 */
@RestController
@RequestMapping("/api/admin/resources")
public class AdminResourceController {
    private final LearningResourceService resourceService;

    public AdminResourceController(LearningResourceService resourceService) {
        this.resourceService = resourceService;
    }

    @GetMapping
    public RestBean<List<ResourceVO>> listAll() {
        return RestBean.success(resourceService.listAll());
    }

    /**
     * 当前资源存储方式（本地磁盘 / 对象存储），资源页据此提示新上传文件的去向。
     */
    @GetMapping("/storage")
    public RestBean<StorageStatusVO> storageStatus() {
        return RestBean.success(resourceService.storageStatus());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RestBean<ResourceVO> upload(@RequestParam("file") MultipartFile file,
                                       @RequestParam("title") String title,
                                       @RequestParam(value = "description", required = false) String description,
                                       @RequestParam(value = "visible", defaultValue = "true") boolean visible,
                                       @RequestAttribute("id") Integer accountId) {
        return RestBean.success(resourceService.upload(file, title, description, visible, accountId));
    }

    @PutMapping("/{id}")
    public RestBean<Void> setVisible(@PathVariable Integer id, @RequestBody ResourceVisibleVO vo) {
        if (vo == null || vo.getVisible() == null) {
            return RestBean.failure(400, "visible 不能为空");
        }
        resourceService.setVisible(id, vo.getVisible());
        return RestBean.success();
    }

    @DeleteMapping("/{id}")
    public RestBean<Void> delete(@PathVariable Integer id) {
        resourceService.delete(id);
        return RestBean.success();
    }
}
