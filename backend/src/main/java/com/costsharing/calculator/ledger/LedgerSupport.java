package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 记账簿领域共享辅助组件：权限解析、流水元信息补全、成员聚合、筛选分页与通用格式化/校验工具。
 */
@Component
@RequiredArgsConstructor
public class LedgerSupport {

    public static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final String VIEW_BORNE = "BORNE";
    public static final String VIEW_PAID = "PAID";

    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerWalletRepository walletRepository;
    private final LedgerWalletCategoryRepository walletCategoryRepository;

    public record PageSlice<T>(List<T> items, int total, int page, int pageSize, boolean hasMore) {}

    public LedgerBookService.AccessibleBook resolveEntryAccess(LedgerEntry entry, Long currentAccountId) {
        if (entry.getBookId() == null) {
            if (!Objects.equals(entry.getAccountId(), currentAccountId)) {
                throw new AccessException(404, "记账记录不存在或无权访问");
            }
            LedgerBook personal = bookService.ensurePersonalBook(currentAccountId);
            entry.setBookId(personal.getId());
            return new LedgerBookService.AccessibleBook(personal, LedgerBookMember.ROLE_OWNER);
        }
        return bookService.resolveAccessibleBook(entry.getBookId());
    }

    public void enrichEntries(List<LedgerEntry> entries, LedgerBookService.AccessibleBook access, Long currentAccountId) {
        if (entries == null || entries.isEmpty()) return;
        List<LedgerCustomCategory> customs = access != null && access.book() != null
                ? customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId())
                : List.of();
        enrichEntries(entries, access, currentAccountId, customs);
    }

    public void enrichEntries(
            List<LedgerEntry> entries,
            LedgerBookService.AccessibleBook access,
            Long currentAccountId,
            List<LedgerCustomCategory> customs) {
        enrichEntries(entries, access, currentAccountId, customs, null, VIEW_BORNE);
    }

    public void enrichEntries(
            List<LedgerEntry> entries,
            LedgerBookService.AccessibleBook access,
            Long currentAccountId,
            List<LedgerCustomCategory> customs,
            Long scopedMemberId,
            String memberView) {
        if (entries == null || entries.isEmpty()) return;
        Set<Long> accountIds = new HashSet<>();
        Set<Long> walletIds = new HashSet<>();
        Set<Long> walletCategoryIds = new HashSet<>();
        for (LedgerEntry entry : entries) {
            if (entry.getAccountId() != null) accountIds.add(entry.getAccountId());
            if (entry.getWalletId() != null) walletIds.add(entry.getWalletId());
            if (entry.getWalletCategoryId() != null) walletCategoryIds.add(entry.getWalletCategoryId());
            if (entry.getSplitShares() != null) {
                for (LedgerEntryShare s : entry.getSplitShares()) {
                    if (s != null && s.getAccountId() != null) {
                        accountIds.add(s.getAccountId());
                    }
                }
            }
        }
        Map<Long, String> names = bookService.resolveAccountNames(accountIds);
        Map<Long, String> walletNames = walletIds.isEmpty()
                ? Map.of()
                : walletRepository.findByIdIn(walletIds).stream()
                .collect(Collectors.toMap(LedgerWallet::getId, LedgerWallet::getName, (a, b) -> a));
        Map<Long, String> walletCategoryNames = walletCategoryIds.isEmpty()
                ? Map.of()
                : walletCategoryRepository.findByIdIn(walletCategoryIds).stream()
                .collect(Collectors.toMap(LedgerWalletCategory::getId, LedgerWalletCategory::getName, (a, b) -> a));
        String normalizedView = normalizeMemberView(memberView);
        for (LedgerEntry entry : entries) {
            entry.setRecorderName(names.getOrDefault(entry.getAccountId(), "微信用户"));
            entry.setCanEdit(access.isOwner() || Objects.equals(entry.getAccountId(), currentAccountId));
            if (entry.getWalletId() != null) {
                String latestWalletName = walletNames.get(entry.getWalletId());
                if (latestWalletName != null && !latestWalletName.isBlank()) {
                    entry.setWalletName(latestWalletName);
                }
            }
            if (entry.getWalletCategoryId() != null) {
                String latestCatName = walletCategoryNames.get(entry.getWalletCategoryId());
                if (latestCatName != null && !latestCatName.isBlank()) {
                    entry.setWalletCategoryName(latestCatName);
                }
            }
            if (entry.getSplitShares() != null) {
                for (LedgerEntryShare s : entry.getSplitShares()) {
                    if (s != null && s.getAccountId() != null) {
                        String latestName = names.get(s.getAccountId());
                        if (latestName != null && !latestName.isBlank()) {
                            s.setDisplayName(latestName);
                        }
                    }
                }
            }
            entry.setEffectiveAmount(resolveEntryAmountForView(entry, scopedMemberId, normalizedView));
            entry.setMyShareAmount(currentAccountId != null
                    ? entry.shareAmountFor(currentAccountId)
                    : entry.effectiveBookAmount());
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                    entry.getType(), entry.getCategoryKey(), entry.getCategoryName(), customs);
            entry.setParentCategoryKey(parent.key());
            entry.setParentCategoryName(parent.name());
        }
    }

    public List<LedgerDtos.MemberStat> buildMemberStats(LedgerBook book, List<LedgerEntry> entries) {
        List<LedgerBookMember> activeMembers = bookService.findBookMembers(book.getId());
        Map<Long, String> roleMap = new LinkedHashMap<>();
        roleMap.put(book.getOwnerId(), LedgerBookMember.ROLE_OWNER);
        for (LedgerBookMember m : activeMembers) {
            roleMap.put(m.getAccountId(), Objects.equals(book.getOwnerId(), m.getAccountId())
                    ? LedgerBookMember.ROLE_OWNER : LedgerBookMember.ROLE_MEMBER);
        }

        // bucket: [0]=borneExpense, [1]=income, [2]=borneCount, [3]=paidExpense, [4]=paidCount
        Map<Long, BigDecimal[]> statsByAccount = new LinkedHashMap<>();
        for (Long accId : roleMap.keySet()) {
            statsByAccount.put(accId, new BigDecimal[]{
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
            });
        }

        BigDecimal totalBorneExpense = BigDecimal.ZERO;
        BigDecimal totalPaidExpense = BigDecimal.ZERO;
        for (LedgerEntry entry : entries) {
            if (entry.isExcludedFromSummary()) continue;
            Long payerId = entry.getAccountId();
            roleMap.putIfAbsent(payerId, "FORMER");
            BigDecimal[] payerBucket = statsByAccount.computeIfAbsent(payerId, k -> new BigDecimal[]{
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
            });
            BigDecimal rawAmt = entry.getAmount() == null ? BigDecimal.ZERO : entry.getAmount();

            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                payerBucket[1] = payerBucket[1].add(rawAmt);
                payerBucket[2] = payerBucket[2].add(BigDecimal.ONE);
                payerBucket[4] = payerBucket[4].add(BigDecimal.ONE);
            } else {
                payerBucket[3] = payerBucket[3].add(rawAmt);
                payerBucket[4] = payerBucket[4].add(BigDecimal.ONE);
                totalPaidExpense = totalPaidExpense.add(rawAmt);

                if (entry.hasSplitShares()) {
                    for (LedgerEntryShare share : entry.getSplitShares()) {
                        if (share == null || share.getAccountId() == null || share.getAmount() == null) continue;
                        if (share.getAmount().signum() <= 0) continue;
                        Long shareAccId = share.getAccountId();
                        roleMap.putIfAbsent(shareAccId, "FORMER");
                        BigDecimal[] shareBucket = statsByAccount.computeIfAbsent(shareAccId, k -> new BigDecimal[]{
                                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
                        });
                        shareBucket[0] = shareBucket[0].add(share.getAmount());
                        shareBucket[2] = shareBucket[2].add(BigDecimal.ONE);
                        totalBorneExpense = totalBorneExpense.add(share.getAmount());
                    }
                } else {
                    payerBucket[0] = payerBucket[0].add(rawAmt);
                    payerBucket[2] = payerBucket[2].add(BigDecimal.ONE);
                    totalBorneExpense = totalBorneExpense.add(rawAmt);
                }
            }
        }

        Map<Long, String> names = bookService.resolveAccountNames(statsByAccount.keySet());
        Map<Long, String> avatars = bookService.resolveAccountAvatars(statsByAccount.keySet());
        BigDecimal finalBorneTotal = totalBorneExpense;
        BigDecimal finalPaidTotal = totalPaidExpense;
        boolean hasSplitShares = entries.stream().anyMatch(LedgerEntry::hasSplitShares);

        return statsByAccount.entrySet().stream()
                .map(e -> {
                    Long accId = e.getKey();
                    BigDecimal expense = scale(e.getValue()[0]);
                    BigDecimal income = scale(e.getValue()[1]);
                    int count = e.getValue()[2].intValue();
                    BigDecimal paidExpense = scale(e.getValue()[3]);
                    int paidCount = e.getValue()[4].intValue();
                    double pct = finalBorneTotal.signum() > 0
                            ? expense.multiply(BigDecimal.valueOf(100))
                            .divide(finalBorneTotal, 1, RoundingMode.HALF_UP)
                            .doubleValue()
                            : 0.0;
                    double paidPct = finalPaidTotal.signum() > 0
                            ? paidExpense.multiply(BigDecimal.valueOf(100))
                            .divide(finalPaidTotal, 1, RoundingMode.HALF_UP)
                            .doubleValue()
                            : 0.0;
                    BigDecimal netSettlement = scale(paidExpense.subtract(expense));
                    return new LedgerDtos.MemberStat(
                            accId,
                            names.getOrDefault(accId, "微信用户"),
                            roleMap.getOrDefault(accId, "MEMBER"),
                            expense,
                            income,
                            count,
                            pct,
                            paidExpense,
                            paidCount,
                            paidPct,
                            netSettlement,
                            hasSplitShares,
                            avatars.get(accId)
                    );
                })
                .sorted(Comparator
                        .comparing(LedgerDtos.MemberStat::expense, Comparator.reverseOrder())
                        .thenComparing(LedgerDtos.MemberStat::paidExpense, Comparator.reverseOrder())
                        .thenComparing(m -> !LedgerBookMember.ROLE_OWNER.equals(m.role())))
                .toList();
    }

    public String resolveSelectedMemberName(Long memberId, List<LedgerDtos.MemberStat> memberStats) {
        if (memberId == null) return null;
        return memberStats.stream()
                .filter(m -> Objects.equals(m.accountId(), memberId))
                .map(LedgerDtos.MemberStat::displayName)
                .findFirst()
                .orElseGet(() -> bookService.resolveAccountNames(Set.of(memberId)).getOrDefault(memberId, "微信用户"));
    }

    public static List<LedgerEntry> filterEntries(
            List<LedgerEntry> entries,
            LocalDate date,
            String type,
            String categoryKey,
            String keyword,
            List<LedgerCustomCategory> customs) {
        boolean filterByParentGroup = categoryKey != null && !categoryKey.isBlank()
                && LedgerCategoryCatalog.isParentGroupKey(categoryKey, customs);
        return entries.stream()
                .filter(e -> date == null || date.equals(e.getEntryDate()))
                .filter(e -> type == null || type.isBlank() || type.equalsIgnoreCase(e.getType()))
                .filter(e -> {
                    if (categoryKey == null || categoryKey.isBlank()) return true;
                    if (filterByParentGroup) {
                        LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                                e.getType(), e.getCategoryKey(), e.getCategoryName(), customs);
                        return categoryKey.equalsIgnoreCase(parent.key());
                    }
                    return categoryKey.equalsIgnoreCase(e.getCategoryKey());
                })
                .filter(e -> matchesKeyword(e, keyword, customs))
                .toList();
    }

    public static <T> PageSlice<T> paginate(List<T> items, Integer page, Integer pageSize, int maxPageSize) {
        int total = items == null ? 0 : items.size();
        if (page == null && pageSize == null) {
            return new PageSlice<>(items == null ? List.of() : items, total, 1, total, false);
        }
        int safePage = page == null ? 1 : Math.max(1, page);
        int safeSize = pageSize == null ? 30 : Math.max(1, Math.min(maxPageSize, pageSize));
        int fromIndex = (safePage - 1) * safeSize;
        if (fromIndex >= total) {
            return new PageSlice<>(List.of(), total, safePage, safeSize, false);
        }
        int toIndex = Math.min(total, fromIndex + safeSize);
        List<T> slice = new ArrayList<>(items.subList(fromIndex, toIndex));
        return new PageSlice<>(slice, total, safePage, safeSize, toIndex < total);
    }

    public static List<LedgerDtos.SettlementTransfer> simplifyDebts(List<LedgerDtos.SettlementMemberBalance> balances) {
        record Party(Long accountId, String name, BigDecimal[] remain) {}
        List<Party> debtors = new ArrayList<>();
        List<Party> creditors = new ArrayList<>();
        for (LedgerDtos.SettlementMemberBalance b : balances) {
            if (b.netBalance().signum() < 0) {
                debtors.add(new Party(b.accountId(), b.displayName(), new BigDecimal[]{b.netBalance().abs()}));
            } else if (b.netBalance().signum() > 0) {
                creditors.add(new Party(b.accountId(), b.displayName(), new BigDecimal[]{b.netBalance()}));
            }
        }
        debtors.sort((a, b) -> b.remain()[0].compareTo(a.remain()[0]));
        creditors.sort((a, b) -> b.remain()[0].compareTo(a.remain()[0]));

        List<LedgerDtos.SettlementTransfer> transfers = new ArrayList<>();
        int i = 0, j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            Party d = debtors.get(i);
            Party c = creditors.get(j);
            BigDecimal amt = d.remain()[0].min(c.remain()[0]).setScale(2, RoundingMode.HALF_UP);
            if (amt.signum() > 0) {
                transfers.add(new LedgerDtos.SettlementTransfer(
                        d.accountId(), d.name(), c.accountId(), c.name(), amt));
            }
            d.remain()[0] = d.remain()[0].subtract(amt);
            c.remain()[0] = c.remain()[0].subtract(amt);
            if (d.remain()[0].compareTo(new BigDecimal("0.01")) < 0) i++;
            if (c.remain()[0].compareTo(new BigDecimal("0.01")) < 0) j++;
        }
        return transfers;
    }

    public static String normalizeMemberView(String raw) {
        if (raw != null && VIEW_PAID.equalsIgnoreCase(raw.trim())) {
            return VIEW_PAID;
        }
        return VIEW_BORNE;
    }

    public static List<LedgerEntry> scopeEntriesForMember(
            List<LedgerEntry> entries, Long memberId, String memberView) {
        if (entries == null || entries.isEmpty() || memberId == null) {
            return entries == null ? List.of() : entries;
        }
        String mode = normalizeMemberView(memberView);
        if (VIEW_PAID.equals(mode)) {
            return entries.stream()
                    .filter(e -> Objects.equals(e.getAccountId(), memberId))
                    .toList();
        }
        return entries.stream()
                .filter(e -> e.involvesMember(memberId))
                .toList();
    }

    public static BigDecimal resolveEntryAmountForView(
            LedgerEntry entry, Long memberId, String memberView) {
        if (entry == null || entry.getAmount() == null) {
            return scale(BigDecimal.ZERO);
        }
        if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
            return (memberId == null || Objects.equals(entry.getAccountId(), memberId))
                    ? scale(entry.getAmount())
                    : scale(BigDecimal.ZERO);
        }
        if (memberId == null) {
            return entry.effectiveBookAmount();
        }
        if (VIEW_PAID.equals(normalizeMemberView(memberView))) {
            return Objects.equals(entry.getAccountId(), memberId)
                    ? scale(entry.getAmount())
                    : scale(BigDecimal.ZERO);
        }
        return entry.shareAmountFor(memberId);
    }

    public static BigDecimal sumByType(List<LedgerEntry> entries, String type) {
        return sumByType(entries, type, null, VIEW_BORNE);
    }

    public static BigDecimal sumByType(List<LedgerEntry> entries, String type, Long memberId, String memberView) {
        if (entries == null || entries.isEmpty()) return BigDecimal.ZERO;
        return entries.stream()
                .filter(e -> !e.isExcludedFromSummary() && type.equals(e.getType()))
                .map(e -> resolveEntryAmountForView(e, memberId, memberView))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static double changePercent(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return current.signum() > 0 ? 100.0 : 0.0;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public static String formatYearMonth(int year, int month) {
        return year + "-" + String.format("%02d", month);
    }

    public static String safeText(String value, String fallback, int max) {
        if (value == null || value.isBlank()) return fallback;
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    public static String safeHexColor(String value, String fallback) {
        if (value != null && value.trim().matches("^#[0-9a-fA-F]{6}$")) {
            return value.trim();
        }
        return fallback;
    }

    public static String csvCell(String raw) {
        String s = raw == null ? "" : raw;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    public static String formatSourceLabel(String sourceType) {
        if ("VOICE".equalsIgnoreCase(sourceType)) return "语音记账";
        if ("TEXT".equalsIgnoreCase(sourceType)) return "文字速记";
        return "手动记账";
    }

    public static String normalizeSourceType(String raw) {
        if (raw == null) return "MANUAL";
        String upper = raw.trim().toUpperCase();
        return switch (upper) {
            case "VOICE", "TEXT", "MANUAL" -> upper;
            default -> "MANUAL";
        };
    }

    public static boolean matchesKeyword(LedgerEntry entry, String keyword, List<LedgerCustomCategory> customs) {
        if (keyword == null || keyword.isBlank()) return true;
        String needle = keyword.trim().toLowerCase();
        LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                entry.getType(), entry.getCategoryKey(), entry.getCategoryName(), customs);
        return containsIgnoreCase(entry.getTitle(), needle)
                || containsIgnoreCase(entry.getNote(), needle)
                || containsIgnoreCase(entry.getCategoryName(), needle)
                || containsIgnoreCase(parent.name(), needle)
                || containsIgnoreCase(entry.getPaymentMethod(), needle);
    }

    public static boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    public static void validateYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("年月参数无效");
        }
    }

    public static BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    public static String trimToMax(String text, int max) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
