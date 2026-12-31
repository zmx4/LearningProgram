package com.tick.identity.internal;

public interface TotpService {
    public String createSecret();
    public String getQrCodeUrl(String account, String issuer, String secret);
    public boolean verifyCode(String secret, int code);
}
