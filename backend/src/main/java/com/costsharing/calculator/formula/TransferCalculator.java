package com.costsharing.calculator.formula;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * 按需计算最小转账次数净结算方案。
 * 若未指定任何垫付人，返回空列表（保持「默认无感、不跟踪收款」）。
 */
public final class TransferCalculator {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private TransferCalculator() {}

    public static Map<String, String> normalizePayers(Map<String, String> rawPayers, CalculatorConfig config) {
        if (rawPayers == null || rawPayers.isEmpty() || config == null) {
            return null;
        }
        Set<String> memberKeys = new HashSet<>();
        if (config.getMembers() != null) {
            config.getMembers().forEach(m -> {
                if (m != null && m.getKey() != null) memberKeys.add(m.getKey());
            });
        }
        Set<String> feeKeys = new HashSet<>();
        FeeCatalog.definitions(config).forEach(f -> feeKeys.add(f.getKey()));

        Map<String, String> cleaned = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : rawPayers.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey().trim();
            String payer = entry.getValue() == null ? "" : entry.getValue().trim();
            if (key.isEmpty() || payer.isEmpty()) continue;
            if (!"*".equals(key) && !feeKeys.contains(key)) continue;
            if (!memberKeys.contains(payer)) {
                throw new IllegalArgumentException("垫付人不存在，请重新选择");
            }
            cleaned.put(key, payer);
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    public static Map<String, BigDecimal> normalizePaidAmounts(Map<String, BigDecimal> rawPaidAmounts, CalculatorConfig config) {
        if (rawPaidAmounts == null || rawPaidAmounts.isEmpty() || config == null) {
            return null;
        }
        Set<String> memberKeys = new HashSet<>();
        if (config.getMembers() != null) {
            config.getMembers().forEach(m -> {
                if (m != null && m.getKey() != null) memberKeys.add(m.getKey());
            });
        }
        Map<String, BigDecimal> cleaned = new LinkedHashMap<>();
        for (Map.Entry<String, BigDecimal> entry : rawPaidAmounts.entrySet()) {
            String memberKey = entry.getKey() == null ? "" : entry.getKey().trim();
            BigDecimal rawAmt = entry.getValue();
            if (memberKey.isEmpty() || rawAmt == null) continue;
            if (!memberKeys.contains(memberKey)) {
                throw new IllegalArgumentException("垫付人不存在，请重新选择");
            }
            BigDecimal amt = rawAmt.setScale(2, RoundingMode.HALF_UP);
            if (amt.signum() < 0) {
                throw new IllegalArgumentException("垫付金额不能为负数");
            }
            if (amt.signum() > 0) {
                cleaned.put(memberKey, amt);
            }
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    public static List<BillTransfer> compute(List<ShareResult> shares,
                                             List<FeeAmount> fees,
                                             Map<String, String> payers,
                                             List<BillTransfer> previousTransfers) {
        return compute(shares, fees, payers, null, previousTransfers);
    }

    public static List<BillTransfer> compute(List<ShareResult> shares,
                                             List<FeeAmount> fees,
                                             Map<String, String> payers,
                                             Map<String, BigDecimal> paidAmounts,
                                             List<BillTransfer> previousTransfers) {
        boolean hasPaidAmounts = paidAmounts != null && !paidAmounts.isEmpty();
        boolean hasPayers = payers != null && !payers.isEmpty();
        if ((!hasPaidAmounts && !hasPayers) || shares == null || shares.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, BigDecimal> net = new LinkedHashMap<>();
        for (ShareResult share : shares) {
            if (share == null || share.getKey() == null) continue;
            names.put(share.getKey(), share.getName() == null ? share.getKey() : share.getName());
            BigDecimal owed = share.getAmount() == null ? ZERO : share.getAmount().setScale(2, RoundingMode.HALF_UP);
            net.put(share.getKey(), owed.negate());
        }

        BigDecimal totalPaidUpfront = ZERO;
        if (hasPaidAmounts) {
            for (Map.Entry<String, BigDecimal> entry : paidAmounts.entrySet()) {
                String payer = entry.getKey();
                BigDecimal rawAmt = entry.getValue();
                if (payer == null || rawAmt == null || rawAmt.signum() <= 0 || !net.containsKey(payer)) continue;
                BigDecimal amt = rawAmt.setScale(2, RoundingMode.HALF_UP);
                net.put(payer, net.get(payer).add(amt));
                totalPaidUpfront = totalPaidUpfront.add(amt);
            }
        } else if (fees != null) {
            String defaultPayer = payers.get("*");
            for (FeeAmount fee : fees) {
                if (fee == null || fee.getAmount() == null || fee.getAmount().signum() <= 0) continue;
                String payer = payers.getOrDefault(fee.getKey(), defaultPayer);
                if (payer == null || !net.containsKey(payer)) continue;
                BigDecimal amt = fee.getAmount().setScale(2, RoundingMode.HALF_UP);
                net.put(payer, net.get(payer).add(amt));
                totalPaidUpfront = totalPaidUpfront.add(amt);
            }
        }
        if (totalPaidUpfront.signum() <= 0) {
            return Collections.emptyList();
        }

        Map<String, BillTransfer> prevById = new HashMap<>();
        if (previousTransfers != null) {
            for (BillTransfer prev : previousTransfers) {
                if (prev != null && prev.getId() != null) {
                    prevById.put(prev.getId(), prev);
                }
            }
        }

        List<Map.Entry<String, BigDecimal>> creditors = new ArrayList<>();
        List<Map.Entry<String, BigDecimal>> debtors = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : net.entrySet()) {
            if (entry.getValue().signum() > 0) {
                creditors.add(new AbstractMap.SimpleEntry<>(entry.getKey(), entry.getValue()));
            } else if (entry.getValue().signum() < 0) {
                debtors.add(new AbstractMap.SimpleEntry<>(entry.getKey(), entry.getValue().negate()));
            }
        }
        creditors.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        debtors.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<BillTransfer> transfers = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            var debtor = debtors.get(i);
            var creditor = creditors.get(j);
            BigDecimal move = debtor.getValue().min(creditor.getValue()).setScale(2, RoundingMode.HALF_UP);
            if (move.signum() > 0) {
                String id = debtor.getKey() + "->" + creditor.getKey();
                BillTransfer prev = prevById.get(id);
                boolean keepPaid = prev != null && prev.isPaid() && prev.getAmount() != null && prev.getAmount().compareTo(move) == 0;
                transfers.add(new BillTransfer(
                        id,
                        debtor.getKey(),
                        names.getOrDefault(debtor.getKey(), debtor.getKey()),
                        creditor.getKey(),
                        names.getOrDefault(creditor.getKey(), creditor.getKey()),
                        move,
                        keepPaid,
                        keepPaid ? prev.getPaidAt() : null
                ));
            }
            debtor.setValue(debtor.getValue().subtract(move));
            creditor.setValue(creditor.getValue().subtract(move));
            if (debtor.getValue().signum() == 0) i++;
            if (creditor.getValue().signum() == 0) j++;
        }
        return transfers;
    }

    public static boolean hasUnsettled(List<BillTransfer> transfers) {
        if (transfers == null || transfers.isEmpty()) return false;
        return transfers.stream().anyMatch(t -> t != null && !t.isPaid());
    }
}
