package com.costsharing.calculator.auth;

import com.costsharing.calculator.ledger.LedgerEntryRepository;
import com.costsharing.calculator.theme.OfficialThemeService;
import com.costsharing.calculator.theme.ThemeEntitlementService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Service @RequiredArgsConstructor
public class AuthService {
    private final WechatIdentity identity;
    private final AccountRepository accounts;
    private final LoginSessionRepository sessions;
    private final AccountRegistration registration;
    private final LedgerEntryRepository ledgerEntries;
    private final ThemeEntitlementService entitlementService;
    private final OfficialThemeService officialThemeService;
    private final ObjectMapper objectMapper;
    public record LoginResult(
            String token,
            Account account,
            boolean referralRewarded,
            String inviterName,
            int referralTicketsGranted
    ) {}
    public record AccountProfile(
            Long id,
            String displayName,
            String themeKey,
            String avatar,
            long ledgerEntryCount,
            long ledgerDaysCount,
            String customThemeJson,
            String homeLayoutJson,
            String categorySkinJson,
            boolean themeUnlimited
    ) {}

    public AccountProfile profile(Account account) {
        if (account == null) throw new AccessException(401, "请重新登录");
        long count = ledgerEntries.countByAccountId(account.getId());
        long days = count > 0 ? ledgerEntries.countDistinctEntryDateByAccountId(account.getId()) : 0L;
        String resolvedTheme = (account.getThemeKey() == null || account.getThemeKey().isBlank())
                ? "mint-sakura"
                : account.getThemeKey();
        return new AccountProfile(
                account.getId(),
                account.getDisplayName(),
                resolvedTheme,
                account.getAvatar(),
                count,
                days,
                account.getCustomThemeJson(),
                account.getHomeLayoutJson(),
                account.getCategorySkinJson(),
                Boolean.TRUE.equals(account.getThemeUnlimited())
        );
    }

    @Transactional
    public LoginResult login(String code) {
        return login(code, null, null, null);
    }

    @Transactional
    public LoginResult login(String code, Long inviterId, String inviteScene, String invitePackKey) {
        String openid = identity.exchange(code);
        Account account;
        boolean newlyCreated = false;
        try {
            var reg = registration.findOrCreateWithStatus(openid);
            account = reg.account();
            newlyCreated = reg.newlyCreated();
        } catch (org.springframework.dao.DataIntegrityViolationException race) {
            account = accounts.findByOpenidHash(Tokens.hash(openid)).orElseThrow(() -> race);
        }
        ThemeEntitlementService.ReferralGrantResult grant = newlyCreated
                ? entitlementService.handleNewAccountReferral(account, inviterId, inviteScene, invitePackKey)
                : new ThemeEntitlementService.ReferralGrantResult(false, null, 0);
        if (grant.rewarded()) {
            account = accounts.findById(account.getId()).orElse(account);
        }
        if (newlyCreated
                && (account.getCustomThemeJson() == null || account.getCustomThemeJson().isBlank())
                && (account.getHomeLayoutJson() == null || account.getHomeLayoutJson().isBlank())) {
            final Account targetAcc = account;
            officialThemeService.buildDefaultNewUserThemeSeed().ifPresent(seed -> {
                targetAcc.setThemeKey(seed.themeKey());
                targetAcc.setCustomThemeJson(seed.customThemeJson());
                targetAcc.setHomeLayoutJson(seed.homeLayoutJson());
                if (seed.categorySkinJson() != null && !seed.categorySkinJson().isBlank()) {
                    targetAcc.setCategorySkinJson(seed.categorySkinJson());
                }
                accounts.save(targetAcc);
            });
        }
        String token = Tokens.create();
        var session = new LoginSession(); session.setTokenHash(Tokens.hash(token));
        session.setAccountId(account.getId()); session.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        sessions.save(session);
        return new LoginResult(token, account, grant.rewarded(), grant.inviterName(), grant.ticketsGranted());
    }

    /** 每日凌晨定时清理过期会话，避免在并发登录事务内执行全表范围删除引发索引间隙锁竞争。 */
    @Scheduled(cron = "0 15 4 * * *", zone = "Asia/Shanghai")
    @Transactional
    public void purgeExpiredSessions() {
        try {
            sessions.deleteByExpiresAtBefore(Instant.now());
        } catch (Exception e) {
            log.warn("清理过期登录会话失败", e);
        }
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

    @Transactional
    public AccountProfile updateCustomTheme(String customThemeJson, Boolean activate) {
        String normalized = validateJsonPayload(customThemeJson, 8000, "自定义主题配置");
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        if (Boolean.TRUE.equals(activate) && normalized != null) {
            String activeSavedId = extractActiveSavedId(normalized);
            if (activeSavedId != null && activeSavedId.startsWith("official-")) {
                entitlementService.assertOfficialPackUsable(account, activeSavedId);
            }
        }
        account.setCustomThemeJson(normalized);
        if (Boolean.TRUE.equals(activate) && normalized != null) {
            account.setThemeKey("custom");
        }
        return profile(accounts.save(account));
    }

    private String extractActiveSavedId(String normalizedJson) {
        try {
            JsonNode node = objectMapper.readTree(normalizedJson);
            if (node != null && node.has("activeSavedId") && node.get("activeSavedId").isTextual()) {
                return node.get("activeSavedId").asText("").trim().toLowerCase();
            }
        } catch (Exception ignore) {}
        return null;
    }

    @Transactional
    public AccountProfile updateHomeLayout(String homeLayoutJson) {
        String normalized = validateJsonPayload(homeLayoutJson, 32000, "首页卡片配置");
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        if (normalized != null) {
            entitlementService.assertHomeLayoutOfficialAssetsUsable(account, normalized);
        }
        account.setHomeLayoutJson(normalized);
        return profile(accounts.save(account));
    }

    @Transactional
    public AccountProfile updateCategorySkin(String categorySkinJson) {
        String normalized = validateJsonPayload(categorySkinJson, 48000, "类目皮肤配置");
        var account = accounts.findById(CurrentAccount.id()).orElseThrow();
        if (normalized != null) {
            entitlementService.assertHomeLayoutOfficialAssetsUsable(account, normalized);
            String sourceThemeKey = extractStringField(normalized, "sourceThemeKey");
            if (sourceThemeKey != null && sourceThemeKey.startsWith("official-")) {
                entitlementService.assertOfficialPackUsable(account, sourceThemeKey);
            }
        }
        account.setCategorySkinJson(normalized);
        return profile(accounts.save(account));
    }

    private String extractStringField(String normalizedJson, String field) {
        try {
            JsonNode node = objectMapper.readTree(normalizedJson);
            if (node != null && node.has(field) && node.get(field).isTextual()) {
                return node.get(field).asText("").trim().toLowerCase();
            }
        } catch (Exception ignore) {}
        return null;
    }

    private String validateJsonPayload(String raw, int maxLen, String label) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.length() > maxLen) {
            throw new AccessException(400, label + "过大");
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            if (node == null || !node.isObject()) {
                throw new AccessException(400, label + "格式不正确");
            }
            return objectMapper.writeValueAsString(node);
        } catch (AccessException e) {
            throw e;
        } catch (Exception e) {
            throw new AccessException(400, label + "不是合法 JSON");
        }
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
