package com.tick.identity.internal;

import com.tick.identity.api.AccountDirectory;
import com.tick.identity.internal.persistence.AccountMapper;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AccountDirectoryImpl implements AccountDirectory {
    private final AccountMapper mapper;
    private final AvatarService avatars;

    public AccountDirectoryImpl(AccountMapper mapper, AvatarService avatars) {
        this.mapper = mapper;
        this.avatars = avatars;
    }

    @Override
    public Map<Integer, DisplayAccount> findByIds(Collection<Integer> ids) {
        Set<Integer> unique = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (unique.isEmpty()) return Map.of();
        boolean showAvatar = avatars.enabled();
        Map<Integer, DisplayAccount> result = new HashMap<>();
        for (DisplayAccount account : mapper.displayAccounts(unique)) {
            result.put(account.id(), showAvatar ? account : new DisplayAccount(account.id(), account.username(), null));
        }
        return Map.copyOf(result);
    }

    @Override
    public MemberProfile memberProfile(Integer id) {
        MemberProfile profile = mapper.memberProfile(id);
        if (profile == null || avatars.enabled()) return profile;
        return new MemberProfile(profile.username(), profile.email(), profile.bio(), null);
    }

    @Override
    public boolean isAdmin(Integer id) {
        return id != null && "admin".equals(mapper.role(id));
    }
}
