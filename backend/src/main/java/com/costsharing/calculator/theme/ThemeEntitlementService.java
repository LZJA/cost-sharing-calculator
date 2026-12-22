package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 主题装扮权益、自定义槽位配额、拉新兑换券与白名单管理服务。
 * 规则：
 * 1. 普通用户免费 3 套「我的主题」保存位置；每成功邀请 1 位新用户注册，邀请人 +1 兑换券 & 多 1 套我的主题位置（封顶 30），被邀新用户 +1 兑换券。
 * 2. theme_unlimited=true 的白名单账号（可在 higheq 后台开关）享有全站精品主题免限 + 30 套位置；
 *    但白名单账号发出的邀请依然正常记录拉新，被邀新用户照常获赠 1 张精品装扮兑换券。
 * 3. 后台可通过 referral_gate_enabled 总开关一键进行全站限时免费活动。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThemeEntitlementService {

    public static final int FREE_CUSTOM_THEME_SLOTS = 3;
    public static final int MAX_CUSTOM_THEME_SLOTS = UserCustomThemeService.MAX_THEMES_PER_ACCOUNT;
    public static final int INVITER_TICKET_REWARD = 1;
    public static final int INVITER_SLOT_REWARD = 1;
    public static final int INVITEE_TICKET_REWARD = 1;

    public static final String CONFIG_GATE_ENABLED = "referral_gate_enabled";
    public static final String LOCKED_PACK_ERROR_MESSAGE = "该精品主题需 1 张装扮券解锁，请前往「外观主题」解锁后再使用";
    private static final Pattern OFFICIAL_THEME_SLUG_PATTERN =
            Pattern.compile("/official-themes/([a-zA-Z0-9_-]+)/");

    private final AccountRepository accountRepo;
    private final OfficialThemePackRepository packRepo;
    private final OfficialThemeConfigRepository configRepo;
    private final UserThemeUnlockRepository unlockRepo;
    private final ReferralRecordRepository referralRepo;
    private final UserCustomThemeRepository customThemeRepo;

    public record EntitlementsDto(
            boolean unlimited,
            boolean gateEnabled,
            int freeSlots,
            int extraSlots,
            int maxSlots,
            int capSlots,
            int tickets,
            long invitedCount,
            List<String> unlockedPackKeys,
            String invitedByName
    ) {}

    public record ReferralGrantResult(
            boolean rewarded,
            String inviterName,
            int ticketsGranted
    ) {}

    public record ReferralItemDto(
            Long inviteeAccountId,
            String inviteeName,
            String scene,
            String packKey,
            int ticketsGranted,
            int slotsGranted,
            long createdAt
    ) {}

    public record AdminAccountEntitlementDto(
            Long accountId,
            String displayName,
            boolean themeUnlimited,
            int tickets,
            int extraSlots,
            int maxSlots,
            long invitedCount,
            long savedThemeCount,
            long unlockedPackCount
    ) {}

    public record AdminUpdateEntitlementRequest(
            Boolean themeUnlimited,
            Integer tickets,
            Integer addTickets,
            Integer extraSlots,
            Integer addExtraSlots
    ) {}

    public record AdminGateRequest(Boolean referralGateEnabled) {}

    public boolean isGateEnabled() {
        return configRepo.findById(CONFIG_GATE_ENABLED)
                .map(OfficialThemeConfig::getConfigValue)
                .map(v -> !"false".equalsIgnoreCase(v.trim()))
                .orElse(true);
    }

    @Transactional
    public boolean setGateEnabled(boolean enabled) {
        OfficialThemeConfig cfg = configRepo.findById(CONFIG_GATE_ENABLED).orElseGet(OfficialThemeConfig::new);
        cfg.setConfigKey(CONFIG_GATE_ENABLED);
        cfg.setConfigValue(enabled ? "true" : "false");
        configRepo.save(cfg);
        return enabled;
    }

    public boolean isUnlimited(Account account) {
        return account != null && Boolean.TRUE.equals(account.getThemeUnlimited());
    }

    /**
     * 服务端兜底校验：当用户尝试启用官方精品主题（official-*）时，
     * 若活动总闸开启、非白名单且该主题为 TICKET 模式但尚未解锁，则拒绝启用。
     */
    @Transactional(readOnly = true)
    public void assertOfficialPackUsable(Account account, String rawThemeKey) {
        String themeKey = sanitizePackKey(rawThemeKey);
        if (themeKey == null || !themeKey.startsWith("official-")) {
            return;
        }
        if (account == null || isUnlimited(account) || !isGateEnabled()) {
            return;
        }
        Optional<OfficialThemePack> packOpt = packRepo.findByThemeKey(themeKey);
        if (packOpt.isEmpty()) {
            return;
        }
        OfficialThemePack pack = packOpt.get();
        if (!"TICKET".equalsIgnoreCase(pack.getUnlockMode())) {
            return;
        }
        if (unlockRepo.existsByAccountIdAndThemeKey(account.getId(), themeKey)) {
            return;
        }
        throw new AccessException(403, LOCKED_PACK_ERROR_MESSAGE);
    }

    /**
     * 服务端兜底校验：当用户保存首页卡片布局（PUT /auth/me/home-layout）时，
     * 拦截所有引用未解锁官方精品主题（/official-themes/<slug>/）素材的写入，
     * 避免旧版小程序或直接调接口绕过前端锁把未解锁精品主题布局落库。
     */
    @Transactional(readOnly = true)
    public void assertHomeLayoutOfficialAssetsUsable(Account account, String homeLayoutJson) {
        if (homeLayoutJson == null || homeLayoutJson.isBlank()) {
            return;
        }
        if (account == null || isUnlimited(account) || !isGateEnabled()) {
            return;
        }
        Matcher matcher = OFFICIAL_THEME_SLUG_PATTERN.matcher(homeLayoutJson);
        Set<String> slugs = new LinkedHashSet<>();
        while (matcher.find()) {
            String slug = matcher.group(1);
            if (slug != null && !slug.isBlank()) {
                slugs.add(slug.trim().toLowerCase(Locale.ROOT));
            }
        }
        if (slugs.isEmpty()) {
            return;
        }
        for (String slug : slugs) {
            Optional<OfficialThemePack> packOpt = packRepo.findBySlug(slug);
            if (packOpt.isEmpty()) {
                continue;
            }
            OfficialThemePack pack = packOpt.get();
            if (!"TICKET".equalsIgnoreCase(pack.getUnlockMode())) {
                continue;
            }
            if (!unlockRepo.existsByAccountIdAndThemeKey(account.getId(), pack.getThemeKey())) {
                throw new AccessException(403, LOCKED_PACK_ERROR_MESSAGE);
            }
        }
    }

    public int effectiveMaxSlots(Account account) {
        if (account == null) return FREE_CUSTOM_THEME_SLOTS;
        if (isUnlimited(account) || !isGateEnabled()) {
            return MAX_CUSTOM_THEME_SLOTS;
        }
        int extra = account.getExtraThemeSlots() == null ? 0 : Math.max(0, account.getExtraThemeSlots());
        return Math.min(MAX_CUSTOM_THEME_SLOTS, FREE_CUSTOM_THEME_SLOTS + extra);
    }

    @Transactional(readOnly = true)
    public EntitlementsDto getEntitlements(Long accountId) {
        Account account = accountRepo.findById(accountId)
                .orElseThrow(() -> new AccessException(401, "请重新登录"));
        boolean unlimited = isUnlimited(account);
        boolean gateEnabled = isGateEnabled();
        int extraSlots = account.getExtraThemeSlots() == null ? 0 : Math.max(0, account.getExtraThemeSlots());
        int maxSlots = effectiveMaxSlots(account);
        int tickets = account.getThemeTickets() == null ? 0 : Math.max(0, account.getThemeTickets());
        long invitedCount = referralRepo.countByInviterAccountId(accountId);
        List<String> unlockedKeys = unlockRepo.findByAccountIdOrderByCreatedAtDesc(accountId)
                .stream()
                .map(UserThemeUnlock::getThemeKey)
                .toList();
        String invitedByName = null;
        if (account.getInvitedByAccountId() != null) {
            invitedByName = accountRepo.findById(account.getInvitedByAccountId())
                    .map(Account::getDisplayName)
                    .orElse(null);
        }
        return new EntitlementsDto(
                unlimited,
                gateEnabled,
                FREE_CUSTOM_THEME_SLOTS,
                extraSlots,
                maxSlots,
                MAX_CUSTOM_THEME_SLOTS,
                tickets,
                invitedCount,
                unlockedKeys,
                invitedByName
        );
    }

    /**
     * 仅在新微信账号首次注册时调用：原子绑定邀请关系并双向发放奖励（白名单邀请人同样会给新好友发赠券）。
     */
    @Transactional
    public ReferralGrantResult handleNewAccountReferral(
            Account newAccount,
            Long inviterId,
            String rawScene,
            String rawPackKey
    ) {
        if (newAccount == null || newAccount.getId() == null || inviterId == null || inviterId <= 0) {
            return new ReferralGrantResult(false, null, 0);
        }
        if (Objects.equals(newAccount.getId(), inviterId)) {
            return new ReferralGrantResult(false, null, 0);
        }
        if (referralRepo.existsByInviteeAccountId(newAccount.getId())) {
            return new ReferralGrantResult(false, null, 0);
        }
        // 锁定邀请人与新账号，按 ID 升序加锁避免死锁
        Long firstId = Math.min(inviterId, newAccount.getId());
        Long secondId = Math.max(inviterId, newAccount.getId());
        Optional<Account> firstOpt = accountRepo.lockById(firstId);
        Optional<Account> secondOpt = accountRepo.lockById(secondId);
        Account inviter = Objects.equals(firstId, inviterId) ? firstOpt.orElse(null) : secondOpt.orElse(null);
        Account invitee = Objects.equals(firstId, newAccount.getId()) ? firstOpt.orElse(null) : secondOpt.orElse(null);
        if (inviter == null || invitee == null) {
            return new ReferralGrantResult(false, null, 0);
        }
        if (invitee.getInvitedByAccountId() != null || referralRepo.existsByInviteeAccountId(invitee.getId())) {
            return new ReferralGrantResult(false, null, 0);
        }

        String scene = sanitizeScene(rawScene);
        String packKey = sanitizePackKey(rawPackKey);

        ReferralRecord record = new ReferralRecord();
        record.setInviterAccountId(inviter.getId());
        record.setInviteeAccountId(invitee.getId());
        record.setScene(scene);
        record.setPackKey(packKey);
        record.setTicketsToInviter(INVITER_TICKET_REWARD);
        record.setSlotsToInviter(INVITER_SLOT_REWARD);
        record.setTicketsToInvitee(INVITEE_TICKET_REWARD);

        try {
            referralRepo.saveAndFlush(record);
        } catch (DataIntegrityViolationException dup) {
            return new ReferralGrantResult(false, null, 0);
        }

        // 发放邀请人奖励（无论邀请人是否免限都累计，若将来取消白名单仍保留历史拉新所得）
        int prevInviterTickets = inviter.getThemeTickets() == null ? 0 : Math.max(0, inviter.getThemeTickets());
        int prevInviterExtra = inviter.getExtraThemeSlots() == null ? 0 : Math.max(0, inviter.getExtraThemeSlots());
        int maxExtra = Math.max(0, MAX_CUSTOM_THEME_SLOTS - FREE_CUSTOM_THEME_SLOTS);
        inviter.setThemeTickets(prevInviterTickets + INVITER_TICKET_REWARD);
        inviter.setExtraThemeSlots(Math.min(maxExtra, prevInviterExtra + INVITER_SLOT_REWARD));
        accountRepo.save(inviter);

        // 发放新用户欢迎礼券
        int prevInviteeTickets = invitee.getThemeTickets() == null ? 0 : Math.max(0, invitee.getThemeTickets());
        invitee.setInvitedByAccountId(inviter.getId());
        invitee.setThemeTickets(prevInviteeTickets + INVITEE_TICKET_REWARD);
        accountRepo.save(invitee);

        log.info("Granted referral reward: inviter={} -> invitee={}, scene={}, pack={}",
                inviter.getId(), invitee.getId(), scene, packKey);
        return new ReferralGrantResult(true, inviter.getDisplayName(), INVITEE_TICKET_REWARD);
    }

    /**
     * 使用 1 张精品装扮兑换券永久解锁指定官方主题包（幂等；免费/免限/总闸关闭/已解锁时不扣券）。
     */
    @Transactional
    public EntitlementsDto unlockOfficialPack(Long accountId, String rawThemeKey) {
        String themeKey = sanitizePackKey(rawThemeKey);
        if (themeKey == null) {
            throw new AccessException(400, "缺少主题标识");
        }
        OfficialThemePack pack = packRepo.findByThemeKey(themeKey)
                .filter(p -> !Boolean.FALSE.equals(p.getEnabled()))
                .orElseThrow(() -> new AccessException(404, "主题不存在或已下架"));

        Account account = accountRepo.lockById(accountId)
                .orElseThrow(() -> new AccessException(401, "请重新登录"));

        boolean isFreePack = !"TICKET".equalsIgnoreCase(pack.getUnlockMode());
        if (isFreePack || isUnlimited(account) || !isGateEnabled()
                || unlockRepo.existsByAccountIdAndThemeKey(accountId, themeKey)) {
            return getEntitlements(accountId);
        }

        int tickets = account.getThemeTickets() == null ? 0 : Math.max(0, account.getThemeTickets());
        if (tickets < 1) {
            throw new AccessException(400, "兑换券不足，邀请 1 位新好友体验即可获赠 1 张装扮券");
        }

        account.setThemeTickets(tickets - 1);
        accountRepo.save(account);

        UserThemeUnlock unlock = new UserThemeUnlock();
        unlock.setAccountId(accountId);
        unlock.setThemeKey(themeKey);
        unlock.setSource("TICKET");
        try {
            unlockRepo.saveAndFlush(unlock);
        } catch (DataIntegrityViolationException ignore) {
            // 并发重复解锁兜底：回退扣券
            account.setThemeTickets(tickets);
            accountRepo.save(account);
        }
        return getEntitlements(accountId);
    }

    @Transactional(readOnly = true)
    public List<ReferralItemDto> listMyReferrals(Long accountId) {
        List<ReferralRecord> records = referralRepo.findTop50ByInviterAccountIdOrderByCreatedAtDesc(accountId);
        if (records.isEmpty()) return List.of();
        Set<Long> inviteeIds = new HashSet<>();
        for (ReferralRecord r : records) inviteeIds.add(r.getInviteeAccountId());
        Map<Long, String> nameMap = new HashMap<>();
        for (Account a : accountRepo.findAllById(inviteeIds)) {
            nameMap.put(a.getId(), a.getDisplayName());
        }
        return records.stream()
                .map(r -> new ReferralItemDto(
                        r.getInviteeAccountId(),
                        nameMap.getOrDefault(r.getInviteeAccountId(), "新好友"),
                        r.getScene(),
                        r.getPackKey(),
                        r.getTicketsToInviter() == null ? INVITER_TICKET_REWARD : r.getTicketsToInviter(),
                        r.getSlotsToInviter() == null ? INVITER_SLOT_REWARD : r.getSlotsToInviter(),
                        r.getCreatedAt() == null ? 0L : r.getCreatedAt().toEpochMilli()
                ))
                .toList();
    }

    // ==================== 后台管理接口（供 higheq 管理后台调用） ====================

    @Transactional(readOnly = true)
    public List<AdminAccountEntitlementDto> listAdminAccounts(String rawKeyword) {
        String kw = rawKeyword == null ? "" : rawKeyword.trim();
        List<Account> list;
        if (kw.isEmpty()) {
            list = accountRepo.findTop100ByOrderByIdDesc();
        } else if (kw.matches("^\\d+$")) {
            Long id = Long.parseLong(kw);
            list = accountRepo.findById(id).map(List::of).orElse(List.of());
        } else {
            list = accountRepo.findTop100ByDisplayNameContainingIgnoreCaseOrderByIdDesc(kw);
        }
        return list.stream().map(this::toAdminDto).toList();
    }

    @Transactional
    public AdminAccountEntitlementDto updateAdminAccountEntitlement(Long accountId, AdminUpdateEntitlementRequest req) {
        if (accountId == null || req == null) {
            throw new AccessException(400, "缺少账号或更新参数");
        }
        Account account = accountRepo.lockById(accountId)
                .orElseThrow(() -> new AccessException(404, "账号不存在: " + accountId));
        if (req.themeUnlimited() != null) {
            account.setThemeUnlimited(req.themeUnlimited());
        }
        int curTickets = account.getThemeTickets() == null ? 0 : Math.max(0, account.getThemeTickets());
        if (req.tickets() != null) {
            account.setThemeTickets(Math.max(0, Math.min(999, req.tickets())));
        } else if (req.addTickets() != null) {
            account.setThemeTickets(Math.max(0, Math.min(999, curTickets + req.addTickets())));
        }
        int maxExtra = Math.max(0, MAX_CUSTOM_THEME_SLOTS - FREE_CUSTOM_THEME_SLOTS);
        int curExtra = account.getExtraThemeSlots() == null ? 0 : Math.max(0, account.getExtraThemeSlots());
        if (req.extraSlots() != null) {
            account.setExtraThemeSlots(Math.max(0, Math.min(maxExtra, req.extraSlots())));
        } else if (req.addExtraSlots() != null) {
            account.setExtraThemeSlots(Math.max(0, Math.min(maxExtra, curExtra + req.addExtraSlots())));
        }
        Account saved = accountRepo.save(account);
        return toAdminDto(saved);
    }

    private AdminAccountEntitlementDto toAdminDto(Account a) {
        return new AdminAccountEntitlementDto(
                a.getId(),
                a.getDisplayName(),
                isUnlimited(a),
                a.getThemeTickets() == null ? 0 : Math.max(0, a.getThemeTickets()),
                a.getExtraThemeSlots() == null ? 0 : Math.max(0, a.getExtraThemeSlots()),
                effectiveMaxSlots(a),
                referralRepo.countByInviterAccountId(a.getId()),
                customThemeRepo.countByAccountId(a.getId()),
                unlockRepo.findByAccountIdOrderByCreatedAtDesc(a.getId()).size()
        );
    }

    private static String sanitizeScene(String raw) {
        if (raw == null) return "share";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.equals("theme") || s.equals("book") || s.equals("calculator") || s.equals("share")) {
            return s;
        }
        return "share";
    }

    private static String sanitizePackKey(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || s.length() > 64 || !s.matches("^[a-z0-9][a-z0-9_-]*$")) {
            return null;
        }
        return s;
    }
}
