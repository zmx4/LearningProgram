package com.tick.identity.internal;

import com.tick.identity.internal.persistence.Account;
import com.tick.identity.web.response.TotpSetupVO;

public interface TwoFactorService {
    TotpSetupVO setup(Integer accountId, String emailCode);
    String enable(Integer accountId, int code);
    String disable(Integer accountId);
    boolean isEnabled(Account account);
    String createLoginChallenge(Integer accountId);
    Account verifyLoginChallenge(String challenge, int code);
}
