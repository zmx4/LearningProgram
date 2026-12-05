package com.tick.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.entity.dto.Account;
import com.tick.entity.dto.LearningResource;
import com.tick.entity.vo.response.ResourceVO;
import com.tick.mapper.AccountMapper;
import com.tick.mapper.LearningResourceMapper;
import com.tick.mapper.ResourceAccessLogMapper;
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
 * <p>
 * 回查只取 id/username，必须走 {@code selectMaps}：Account 没有无参构造，MyBatis 只能做
 * 构造器自动映射，两列的结果集会抛
 * {@code No constructor found in com.tick.entity.dto.Account matching [Integer, String]}。
 */
class LearningResourceServiceImplTest {

    private final AccountMapper accountMapper = mock(AccountMapper.class);
    private final ResourceAccessLogMapper accessLogMapper = mock(ResourceAccessLogMapper.class);
    private final ResourceStorageManager storageManager = mock(ResourceStorageManager.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final LearningResourceMapper resourceMapper = mock(LearningResourceMapper.class);

    private LearningResourceServiceImpl service;

    /**
     * 脱离 Spring 上下文跑单测时，MyBatis-Plus 的 lambda 列解析需要先注册实体的列缓存，
     * 否则 {@code select(Account::getId)} 会抛 “can not find lambda cache”。
     */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Account.class);
        TableInfoHelper.initTableInfo(assistant, LearningResource.class);
    }

    @BeforeEach
    void setUp() {
        service = new LearningResourceServiceImpl(accountMapper, accessLogMapper, storageManager, eventPublisher);
        ReflectionTestUtils.setField(service, "baseMapper", resourceMapper);
    }

    @Test
    void listAllResolvesUploaderNameFromProjection() {
        when(resourceMapper.selectList(any())).thenReturn(List.of(resource(7)));
        when(accountMapper.selectMaps(any())).thenReturn(List.of(Map.<String, Object>of("id", 7, "username", "tick")));

        List<ResourceVO> resources = service.listAll();

        assertEquals(1, resources.size());
        assertEquals("tick", resources.get(0).getUploaderName());

        // 关键点：只能走 Map 承接的两列投影，不能按实体结果集映射（否则服务端直接 500）
        verify(accountMapper).selectMaps(any());
    }

    @Test
    void listAllLeavesUploaderNameNullWhenAccountMissing() {
        when(resourceMapper.selectList(any())).thenReturn(List.of(resource(88)));
        when(accountMapper.selectMaps(any())).thenReturn(List.of());

        List<ResourceVO> resources = service.listAll();

        assertEquals(1, resources.size());
        assertNull(resources.get(0).getUploaderName());
    }

    private LearningResource resource(Integer accountId) {
        return new LearningResource(1, "第一章课件", null, "第一章.pdf", "abc123.pdf", "local",
                "application/pdf", 1024L, true, accountId, LocalDateTime.now());
    }
}
