package com.tick.discussion.internal;

import com.tick.discussion.internal.persistence.DiscussionPost;
import com.tick.exception.NotFoundException;
import com.tick.identity.api.AccountDirectory;
import com.tick.discussion.internal.persistence.DiscussionCommentMapper;
import com.tick.notification.api.NotificationWriter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 删除文章用异常表达「不存在 / 无权限」，控制器不再需要先查一次再删。
 */
class DiscussionServiceDeleteTest {
    private final AccountDirectory accountDirectory = mock(AccountDirectory.class);

    private DiscussionServiceImpl service() {
        return spy(new DiscussionServiceImpl(
                mock(DiscussionCommentMapper.class),
                accountDirectory,
                mock(NotificationWriter.class)));
    }

    private DiscussionPost post(int id, int authorId) {
        DiscussionPost post = new DiscussionPost();
        post.setId(id);
        post.setAccountId(authorId);
        return post;
    }

    @Test
    void missingPostBecomesNotFound() {
        DiscussionServiceImpl service = service();
        doReturn(null).when(service).getById(7);

        assertThrows(NotFoundException.class, () -> service.deletePost(1, 7));
    }

    @Test
    void nonAuthorWithoutAdminRoleGetsForbidden() {
        DiscussionServiceImpl service = service();
        doReturn(post(7, 2)).when(service).getById(7);
        when(accountDirectory.isAdmin(1)).thenReturn(false);

        assertThrows(SecurityException.class, () -> service.deletePost(1, 7));
    }

    @Test
    void adminCanDeleteAnotherAuthorsPost() {
        DiscussionServiceImpl service = service();
        doReturn(post(7, 2)).when(service).getById(7);
        when(accountDirectory.isAdmin(1)).thenReturn(true);
        doReturn(true).when(service).removeById(7);
        service.deletePost(1, 7);
        verify(service).removeById(7);
    }

    @Test
    void authorCanDeleteOwnPost() {
        DiscussionServiceImpl service = service();
        doReturn(post(7, 1)).when(service).getById(7);
        doReturn(true).when(service).removeById(7);

        service.deletePost(1, 7);

        verify(service).removeById(7);
    }
}
