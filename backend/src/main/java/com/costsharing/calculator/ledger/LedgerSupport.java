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

    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;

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
        if (entries == null || entries.isEmpty()) return;
        Set<Long> accountIds = entries.stream().map(LedgerEntry::getAccountId).collect(Collectors.toSet());
        Map<Long, String> names = bookService.resolveAccountNames(accountIds);
        for (LedgerEntry entry : entries) {
            entry.setRecorderName(names.getOrDefault(entry.getAccountId(), "微信用户"));
            entry.setCanEdit(access.isOwner() || Objects.equals(entry.getAccountId(), currentAccountId));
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

        Map<Long, BigDecimal[]> statsByAccount = new LinkedHashMap<>();
        for (Long accId : roleMap.keySet()) {
            statsByAccount.put(accId, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }

        BigDecimal totalExpense = BigDecimal.ZERO;
        for (LedgerEntry entry : entries) {
            Long accId = entry.getAccountId();
            roleMap.putIfAbsent(accId, "FORMER");
            BigDecimal[] bucket = statsByAccount.computeIfAbsent(
                    accId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
                totalExpense = totalExpense.add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        Map<Long, String> names = bookService.resolveAccountNames(statsByAccount.keySet());
        BigDecimal finalTotalExpense = totalExpense;

        return statsByAccount.entrySet().stream()
                .map(e -> {
                    Long accId = e.getKey();
                    BigDecimal expense = scale(e.getValue()[0]);
                    BigDecimal income = scale(e.getValue()[1]);
                    int count = e.getValue()[2].intValue();
                    double pct = finalTotalExpense.signum() > 0
                            ? expense.multiply(BigDecimal.valueOf(100))
                            .divide(finalTotalExpense, 1, RoundingMode.HALF_UP)
                            .doubleValue()
                            : 0.0;
                    return new LedgerDtos.MemberStat(
                            accId,
                            names.getOrDefault(accId, "微信用户"),
                            roleMap.getOrDefault(accId, "MEMBER"),
                            expense,
                            income,
                            count,
                            pct
                    );
                })
                .sorted(Comparator
                        .comparing(LedgerDtos.MemberStat::expense).reversed()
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

    public static BigDecimal sumByType(List<LedgerEntry> entries, String type) {
        return entries.stream()
                .filter(e -> type.equals(e.getType()))
                .map(LedgerEntry::getAmount)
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
        if ("TEXT".equalsIgnoreCase(sourceType)) return "AI文字";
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
