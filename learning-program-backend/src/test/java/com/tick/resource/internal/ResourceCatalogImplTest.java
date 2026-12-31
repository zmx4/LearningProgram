package com.tick.resource.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.resource.api.ResourceCatalog;
import com.tick.resource.internal.persistence.LearningResource;
import com.tick.resource.internal.persistence.LearningResourceMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResourceCatalogImplTest {
    private final LearningResourceMapper resourceMapper = mock(LearningResourceMapper.class);
    private final ResourceCatalog catalog = new ResourceCatalogImpl(resourceMapper);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                LearningResource.class);
    }

    @Test
    void emptyOrNullIdsSkipQueries() {
        assertTrue(catalog.findByIds(null).isEmpty());
        assertTrue(catalog.findByIds(List.of()).isEmpty());
        assertTrue(catalog.findByIds(Arrays.asList((Integer) null)).isEmpty());
        assertNull(catalog.findById(null));
        verifyNoInteractions(resourceMapper);
    }

    @Test
    void returnsTitlesAndIgnoresMissingResources() {
        when(resourceMapper.selectBatchIds(anyCollection())).thenReturn(List.of(new LearningResource(
                1, "Java 讲义", null, "java.pdf", "abc.pdf", "local", "application/pdf", 1024L,
                true, 9, LocalDateTime.of(2026, 10, 1, 9, 0))));

        Map<Integer, ResourceCatalog.Summary> result = catalog.findByIds(List.of(1, 1, 99));

        assertEquals(Map.of(1, new ResourceCatalog.Summary(1, "Java 讲义")), result);
        assertEquals(new ResourceCatalog.Summary(1, "Java 讲义"), catalog.findById(1));
        verify(resourceMapper, org.mockito.Mockito.times(2)).selectBatchIds(anyCollection());
    }
}
