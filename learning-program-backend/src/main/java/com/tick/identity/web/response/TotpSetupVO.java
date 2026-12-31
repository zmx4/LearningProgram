package com.tick.identity.web.response;

public record TotpSetupVO(String secret, String qrCodeUrl) {
}
