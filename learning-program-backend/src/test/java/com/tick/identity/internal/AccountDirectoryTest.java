package com.tick.identity.internal;

import com.tick.identity.api.AccountDirectory;
import com.tick.identity.api.AccountRecipients;
import com.tick.identity.internal.persistence.AccountMapper;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Import(ContractDatabase.class)
@Transactional
class AccountDirectoryTest {
    @Test
    void batchReadsIgnoreEmptyMissingAndDuplicateIds(@Autowired AccountDirectory directory) {
        assertEquals(Map.of(), directory.findByIds(List.of()));
        assertEquals(Map.of(7, "student7", 8, "student8"), directory.usernames(Arrays.asList(8, 7, 7, null, 404)));
        assertNull(directory.findById(404));
        assertNull(directory.memberProfile(404));
        assertTrue(directory.isAdmin(9));
        assertFalse(directory.isAdmin(7));
        assertFalse(directory.isAdmin(404));
    }

    @Test
    void displayAndDetailRespectAvatarSwitch(@Autowired AccountMapper mapper, @Autowired JdbcTemplate jdbc) {
        jdbc.update("UPDATE db_account SET avatar='pic.png', email='test@example.com', bio='简介' WHERE id=7");
        AvatarService avatars = mock(AvatarService.class);
        AccountDirectory directory = new AccountDirectoryImpl(mapper, avatars);
        assertNull(directory.findById(7).avatar());
        assertNull(directory.memberProfile(7).avatar());
        when(avatars.enabled()).thenReturn(true);
        assertEquals(new AccountDirectory.DisplayAccount(7, "student7", "pic.png"), directory.findById(7));
        assertEquals(new AccountDirectory.MemberProfile("student7", "test@example.com", "简介", "pic.png"),
                directory.memberProfile(7));
    }

    @Test
    @WithMockUser(roles = "user")
    void onlyAdminsCanSelectBroadcastRecipients(@Autowired AccountRecipients recipients) {
        assertThrows(AccessDeniedException.class, recipients::all);
        assertThrows(AccessDeniedException.class, () -> recipients.byRole("admin"));
        assertThrows(AccessDeniedException.class, () -> recipients.byIds(List.of(7)));
    }
}
