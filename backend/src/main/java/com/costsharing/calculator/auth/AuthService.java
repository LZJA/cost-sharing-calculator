package com.costsharing.calculator.auth;

import com.costsharing.calculator.ledger.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service @RequiredArgsConstructor
public class AuthService {
    private final WechatIdentity identity;
    private final AccountRepository accounts;
    private final LoginSessionRepository sessions;
    private final AccountRegistration registration;
    private final LedgerEntryRepository ledgerEntries;
    public record LoginResult(String token, Account account) {}
    public record AccountProfile(Long id, String displayName, String themeKey, String avatar, long ledgerEntryCount, long ledgerDaysCount) {}

    public AccountProfile profile(Account account) {
        if (account == null) throw new AccessException(401, "请重新登录");
        long count = ledgerEntries.countByAccountId(account.getId());
        long days = count > 0 ? ledgerEntries.countDistinctEntryDateByAccountId(account.getId()) : 0L;
        String resolvedTheme = (account.getThemeKey() == null || account.getThemeKey().isBlank())
                ? "mint-sakura"
                : account.getThemeKey();
        return new AccountProfile(account.getId(), account.getDisplayName(), resolvedTheme, account.getAvatar(), count, days);
    }

    @Transactional
    public LoginResult login(String code) {
        String openid = identity.exchange(code);
        Account account;
        try { account=registration.findOrCreate(openid); }
        catch (org.springframework.dao.DataIntegrityViolationException race) {
            account=accounts.findByOpenidHash(Tokens.hash(openid)).orElseThrow(() -> race);
        }
        sessions.deleteByExpiresAtBefore(Instant.now());
        String token = Tokens.create();
        var session = new LoginSession(); session.setTokenHash(Tokens.hash(token));
        session.setAccountId(account.getId()); session.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        sessions.save(session);
        return new LoginResult(token, account);
    }
    public Account authenticate(String token) {
        if (token == null || token.length() != 43) throw new AccessException(401, "请重新登录");
        var session = sessions.findById(Tokens.hash(token)).filter(s -> s.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new AccessException(401, "登录已过期，请重新登录"));
        return accounts.findById(session.getAccountId()).orElseThrow(() -> new AccessException(401, "请重新登录"));
    }
    @Transactional
    public AccountProfile rename(String name) {
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        account.setDisplayName(name.trim());
        return profile(accounts.save(account));
    }
    @Transactional
    public AccountProfile updateTheme(String themeKey) {
        String normalized = themeKey == null ? "" : themeKey.trim().toLowerCase();
        if (!normalized.matches("^[a-z0-9-]{1,40}$")) {
            throw new AccessException(400, "不支持的主题标识");
        }
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        account.setThemeKey(normalized);
        return profile(accounts.save(account));
    }
    @Transactional
    public AccountProfile updateAvatar(String avatar) {
        String normalized = normalizeAvatarUrl(avatar);
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        account.setAvatar(normalized);
        return profile(accounts.save(account));
    }
    public static String normalizeAvatarUrl(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.length() > 500) {
            throw new AccessException(400, "头像地址过长");
        }
        if (!(trimmed.startsWith("cloud://") || trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
            throw new AccessException(400, "不支持的头像地址格式");
        }
        return trimmed;
    }
    @Transactional public void logout(String token) { sessions.deleteById(Tokens.hash(token)); }
}
