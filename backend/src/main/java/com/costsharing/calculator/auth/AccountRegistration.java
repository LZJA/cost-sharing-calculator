package com.costsharing.calculator.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service @RequiredArgsConstructor
public class AccountRegistration {
    private final AccountRepository accounts;

    public record RegistrationResult(Account account, boolean newlyCreated) {}

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public RegistrationResult findOrCreateWithStatus(String openid) {
        return accounts.findByOpenidHash(Tokens.hash(openid))
                .map(existing -> new RegistrationResult(existing, false))
                .orElseGet(() -> {
                    var created = new Account();
                    created.setOpenid(openid);
                    created.setOpenidHash(Tokens.hash(openid));
                    return new RegistrationResult(accounts.saveAndFlush(created), true);
                });
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public Account findOrCreate(String openid) {
        return findOrCreateWithStatus(openid).account();
    }
}
