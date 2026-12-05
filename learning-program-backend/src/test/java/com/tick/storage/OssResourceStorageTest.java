package com.tick.storage;

import com.pig4cloud.plugin.oss.service.OssTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 对象存储：确保交给 AWS SDK 的流可重复读取。
 * <p>
 * 上传入口拿到的是 multipart 的流，不支持 mark/reset，而 SDK 发送前会把请求体取两次，
 * 直接透传会抛 {@code IllegalStateException: Content input stream does not support
 * mark/reset, and was already read once}（线上已踩过一次）。
 */
class OssResourceStorageTest {
    private static final String BUCKET = "learning-resources";

    private final OssTemplate ossTemplate = mock(OssTemplate.class);
    private OssResourceStorage storage;

    @BeforeEach
    void setUp() {
        when(ossTemplate.headBucket(BUCKET)).thenReturn(true);
        storage = new OssResourceStorage(ossTemplate, BUCKET);
    }

    @Test
    void storeHandsSdkARepeatableStream() throws Exception {
        byte[] body = "学习资料".getBytes(StandardCharsets.UTF_8);
        InputStream notRepeatable = new FilterInputStream(new ByteArrayInputStream(body)) {
            @Override
            public boolean markSupported() {
                return false;
            }
        };

        storage.store("abc123.pdf", notRepeatable, body.length, "application/pdf");

        ArgumentCaptor<InputStream> captor = ArgumentCaptor.forClass(InputStream.class);
        verify(ossTemplate).putObject(eq(BUCKET), eq("resources/abc123.pdf"),
                captor.capture(), eq((long) body.length), eq("application/pdf"));

        InputStream uploaded = captor.getValue();
        assertTrue(uploaded.markSupported(), "交给 SDK 的流必须支持 mark/reset");
        byte[] firstRead = uploaded.readAllBytes();
        uploaded.reset();
        byte[] secondRead = uploaded.readAllBytes();
        assertArrayEquals(body, firstRead, "首次读取内容应与上传文件一致");
        assertArrayEquals(body, secondRead, "SDK 第二次取流时也应读到完整内容");
    }

    @Test
    void storeFallsBackToOctetStreamWhenContentTypeMissing() throws Exception {
        byte[] body = new byte[] {1, 2, 3};
        storage.store("abc123.bin", new ByteArrayInputStream(body), body.length, null);

        verify(ossTemplate).putObject(eq(BUCKET), eq("resources/abc123.bin"),
                any(InputStream.class), eq((long) body.length), eq("application/octet-stream"));
    }
}
