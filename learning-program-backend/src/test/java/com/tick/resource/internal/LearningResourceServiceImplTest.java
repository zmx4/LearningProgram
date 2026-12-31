package com.tick.resource.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.resource.internal.persistence.LearningResource;
import com.tick.resource.web.response.ResourceVO;
import com.tick.identity.api.AccountDirectory;
import com.tick.resource.internal.persistence.LearningResourceMapper;
import com.tick.resource.internal.persistence.ResourceAccessLogMapper;
import com.tick.storage.ResourceStorageManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 学习资源列表：上传人昵称按 id 批量回查。
 */
class LearningResourceServiceImplTest {

    private final AccountDirectory accountDirectory = mock(AccountDirectory.class);
    private final ResourceAccessLogMapper accessLogMapper = mock(ResourceAccessLogMapper.class);
    private final ResourceStorageManager storageManager = mock(ResourceStorageManager.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final LearningResourceMapper resourceMapper = mock(LearningResourceMapper.class);

    private LearningResourceServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, LearningResource.class);
    }

    @BeforeEach
    void setUp() {
        service = new LearningResourceServiceImpl(accountDirectory, accessLogMapper, storageManager, eventPublisher);
        ReflectionTestUtils.setField(service, "baseMapper", resourceMapper);
    }

    @Test
    void listAllResolvesUploaderNameFromProjection() {
        when(resourceMapper.selectList(any())).thenReturn(List.of(resource(7)));
        when(accountDirectory.usernames(List.of(7))).thenReturn(Map.of(7, "tick"));

        List<ResourceVO> resources = service.listAll();

        assertEquals(1, resources.size());
        assertEquals("tick", resources.get(0).getUploaderName());

        verify(accountDirectory).usernames(List.of(7));
    }

    @Test
    void listAllLeavesUploaderNameNullWhenAccountMissing() {
        when(resourceMapper.selectList(any())).thenReturn(List.of(resource(88)));
        when(accountDirectory.usernames(List.of(88))).thenReturn(Map.of());

        List<ResourceVO> resources = service.listAll();

        assertEquals(1, resources.size());
        assertNull(resources.get(0).getUploaderName());
    }

    private LearningResource resource(Integer accountId) {
        return new LearningResource(1, "第一章课件", null, "第一章.pdf", "abc123.pdf", "local",
                "application/pdf", 1024L, true, accountId, LocalDateTime.now());
    }
}
