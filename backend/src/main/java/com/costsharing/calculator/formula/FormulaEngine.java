package com.costsharing.calculator.formula;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** 按配置分摊费用。试算、入账和海报共用这个计算入口。 */
public final class FormulaEngine {
    private static final BigDecimal CENT = new BigDecimal("0.01");

    private FormulaEngine() {}

    public static List<ShareResult> calculate(CalculatorConfig config, String ruleName, BillInput input) {
        CalculatorConfigValidator.validate(config);
        if (input == null) throw new IllegalArgumentException("请填写账单费用");
        Map<String, BigDecimal> fees = FeeCatalog.amounts(config, input);
        RuleConfig rule = findRule(config, ruleName);
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        Map<String, List<ShareDetail>> detailsByMember = new LinkedHashMap<>();
        Map<String, String> memberNames = new LinkedHashMap<>();
        config.getMembers().forEach(member -> {
            amounts.put(member.getKey(), new BigDecimal("0.00"));
            detailsByMember.put(member.getKey(), new ArrayList<>());
            memberNames.put(member.getKey(), member.getName());
        });
        Map<String, String> feeNames = new LinkedHashMap<>();
        FeeCatalog.definitions(config).forEach(fee -> feeNames.put(fee.getKey(), fee.getName().trim()));
        Map<String, BigDecimal> remainders = new LinkedHashMap<>();
        for (StepConfig step : rule.getSteps()) {
            if ("share".equals(step.getType())) {
                applyShare(step, config, input, fees, feeNames, amounts, detailsByMember, remainders);
            } else {
                applyTransfer(step, memberNames, amounts, detailsByMember);
            }
        }
        List<ShareResult> results = config.getMembers().stream().map(member -> {
            List<ShareDetail> memberDetails = detailsByMember.get(member.getKey());
            return new ShareResult(
                    member.getKey(),
                    member.getName(),
                    member.getEmoji(),
                    amounts.get(member.getKey()),
                    memberDetails.isEmpty() ? null : List.copyOf(memberDetails)
            );
        }).toList();
        BigDecimal total = fees.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal distributed = amounts.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (distributed.compareTo(total) != 0) throw new IllegalArgumentException("分摊金额合计与总费用不一致，请检查规则");
        return results;
    }

    private static RuleConfig findRule(CalculatorConfig config, String name) {
        if (name == null || name.isBlank()) {
            if (config.getRules().size() == 1) return config.getRules().get(0);
            throw new IllegalArgumentException("请选择分账规则");
        }
        return config.getRules().stream().filter(rule -> name.equals(rule.getName())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("找不到规则: " + name));
    }

    private static void applyShare(StepConfig step, CalculatorConfig config, BillInput input,
                                   Map<String, BigDecimal> fees, Map<String, String> feeNames,
                                   Map<String, BigDecimal> amounts,
                                   Map<String, List<ShareDetail>> detailsByMember,
                                   Map<String, BigDecimal> remainders) {
        List<String> stepSources = StepSources.of(step);
        BigDecimal amount = stepSources.stream().map(source -> feeOf(source, fees, remainders))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<ShareConfig> shares = step.getShares();
        String sourceLabel = describeSources(stepSources, feeNames);
        String sourceKey = String.join(",", stepSources);

        // 1. 固定金额优先承担/抵扣（partial = true，剩余流向下一步）
        boolean isFixed = shares.stream().anyMatch(share -> CalculatorConfigValidator.isFixedAmount(share.getBasis()));
        if (isFixed) {
            List<BigDecimal> desired = new ArrayList<>();
            BigDecimal desiredSum = BigDecimal.ZERO;
            for (ShareConfig share : shares) {
                BigDecimal val = share.getWeight() == null ? BigDecimal.ZERO : share.getWeight().setScale(2, RoundingMode.HALF_UP);
                desired.add(val);
                desiredSum = desiredSum.add(val);
            }
            List<BigDecimal> parts;
            if (desiredSum.signum() == 0 || amount.signum() == 0) {
                parts = desired.stream().map(v -> new BigDecimal("0.00")).toList();
            } else if (desiredSum.compareTo(amount) <= 0) {
                parts = desired;
            } else {
                // 实际总费用低于预设固定金额时，按固定金额比例封顶分配，确保费用守恒不出现负数余款。
                parts = allocate(amount, desired, desiredSum, false);
            }
            for (int i = 0; i < shares.size(); i++) {
                String member = shares.get(i).getMember();
                BigDecimal part = parts.get(i);
                amounts.put(member, amounts.get(member).add(part));
                if (part.signum() != 0) {
                    detailsByMember.get(member).add(new ShareDetail(sourceLabel, sourceKey, part, "固定承担"));
                }
            }
            remainders.put(StepSources.origin(step), amount.subtract(sum(parts)));
            return;
        }

        // 2. 每人独立入住天数加权分摊
        boolean usesMemberDays = shares.stream().anyMatch(share -> CalculatorConfigValidator.usesMemberDays(share.getBasis()));
        if (usesMemberDays) {
            Map<String, Integer> memberDaysMap = input.getMemberDays();
            List<BigDecimal> weights = new ArrayList<>();
            List<Integer> resolvedDays = new ArrayList<>();
            for (ShareConfig share : shares) {
                Integer d = memberDaysMap == null ? 0 : memberDaysMap.getOrDefault(share.getMember(), 0);
                if (d == null) d = 0;
                if (d < 0) {
                    throw new IllegalArgumentException("成员入住天数不能为负数");
                }
                if (input.getTotalDays() != null && input.getTotalDays() > 0 && d > input.getTotalDays()) {
                    throw new IllegalArgumentException("成员入住天数不能超过当月总天数");
                }
                resolvedDays.add(d);
                BigDecimal baseWeight = share.getWeight() == null ? BigDecimal.ONE : share.getWeight();
                weights.add(baseWeight.multiply(BigDecimal.valueOf(d)));
            }
            BigDecimal weightSum = sum(weights);
            if (weightSum.signum() == 0) {
                if (amount.signum() == 0) {
                    return;
                }
                throw new IllegalArgumentException("按每人入住天数分摊时，至少有一位成员的入住天数大于 0");
            }
            List<BigDecimal> parts = allocate(amount, weights, weightSum, false);
            for (int i = 0; i < shares.size(); i++) {
                String member = shares.get(i).getMember();
                BigDecimal part = parts.get(i);
                amounts.put(member, amounts.get(member).add(part));
                if (part.signum() != 0) {
                    detailsByMember.get(member).add(new ShareDetail(sourceLabel, sourceKey, part, "住 " + resolvedDays.get(i) + " 天"));
                }
            }
            return;
        }

        boolean usesDays = shares.stream().anyMatch(share -> CalculatorConfigValidator.usesStayDays(share.getBasis()));
        int memberCount = config.getMembers().size();
        BigDecimal commonDenominator = BigDecimal.ONE;
        if (usesDays) {
            if (input.getTotalDays() == null || input.getTotalDays() < 1) {
                throw new IllegalArgumentException("按天数比例分摊时，周期总天数必须大于 0");
            }
            if (input.getOwnerDays() == null || input.getOwnerDays() < 0 || input.getOwnerDays() > input.getTotalDays()) {
                throw new IllegalArgumentException("参与天数必须在 0 到周期总天数之间");
            }
            commonDenominator = BigDecimal.valueOf((long) input.getTotalDays() * memberCount);
        }
        // 先统一分母，保留精确比例，避免 1/3 等循环小数在半分钱边界产生误差。
        List<BigDecimal> weights = new ArrayList<>();
        for (ShareConfig share : shares) {
            BigDecimal weight = share.getWeight() == null ? BigDecimal.ONE : share.getWeight();
            if (CalculatorConfigValidator.STAY_DAYS_PER_MEMBER.equals(share.getBasis())) {
                weight = weight.multiply(BigDecimal.valueOf(input.getOwnerDays()));
            } else if (CalculatorConfigValidator.STAY_DAYS.equals(share.getBasis())) {
                weight = weight.multiply(BigDecimal.valueOf((long) input.getOwnerDays() * memberCount));
            } else {
                weight = weight.multiply(commonDenominator);
            }
            weights.add(weight);
        }
        boolean partial = Boolean.TRUE.equals(step.getPartial());
        BigDecimal sum = sum(weights);
        if (!partial && sum.signum() == 0) throw new IllegalArgumentException("完整分摊的份额合计必须大于 0");
        BigDecimal denominator = partial ? commonDenominator : sum;
        if (partial && sum.compareTo(denominator) > 0) throw new IllegalArgumentException("只取一部分时，份额合计不能超过 1");
        List<BigDecimal> parts = allocate(amount, weights, denominator, partial);
        boolean allEqualWeights = !usesDays && allSameNonZero(weights);
        for (int i = 0; i < shares.size(); i++) {
            ShareConfig share = shares.get(i);
            String member = share.getMember();
            BigDecimal part = parts.get(i);
            amounts.put(member, amounts.get(member).add(part));
            if (part.signum() != 0) {
                String note = describeShareNote(share, input, allEqualWeights, partial);
                detailsByMember.get(member).add(new ShareDetail(sourceLabel, sourceKey, part, note));
            }
        }
        if (partial) {
            remainders.put(StepSources.origin(step), amount.subtract(sum(parts)));
        }
    }

    private static void applyTransfer(StepConfig step, Map<String, String> memberNames,
                                      Map<String, BigDecimal> amounts,
                                      Map<String, List<ShareDetail>> detailsByMember) {
        BigDecimal ratio = step.getRatio() == null ? BigDecimal.ONE : step.getRatio();
        BigDecimal moved = amounts.get(step.getFrom()).multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        List<BigDecimal> weights = step.getTo().stream()
                .map(receiver -> receiver.getWeight() == null ? BigDecimal.ONE : receiver.getWeight()).toList();
        List<BigDecimal> parts = allocate(moved, weights, sum(weights), false);
        amounts.put(step.getFrom(), amounts.get(step.getFrom()).subtract(moved));
        String fromName = memberNames.getOrDefault(step.getFrom(), step.getFrom());
        String toNames = step.getTo().stream()
                .map(receiver -> memberNames.getOrDefault(receiver.getMember(), receiver.getMember()))
                .distinct()
                .reduce((a, b) -> a + "、" + b)
                .orElse("");
        if (moved.signum() != 0) {
            detailsByMember.get(step.getFrom()).add(new ShareDetail(
                    "转出分担",
                    "transfer:out:" + step.getFrom(),
                    moved.negate(),
                    toNames.isEmpty() ? "转出" : "转由" + toNames + "分担"
            ));
        }
        for (int i = 0; i < step.getTo().size(); i++) {
            String member = step.getTo().get(i).getMember();
            BigDecimal part = parts.get(i);
            amounts.put(member, amounts.get(member).add(part));
            if (part.signum() != 0) {
                detailsByMember.get(member).add(new ShareDetail(
                        "替" + fromName + "分担",
                        "transfer:in:" + step.getFrom(),
                        part,
                        "分担转入"
                ));
            }
        }
    }

    private static String describeSources(List<String> sources, Map<String, String> feeNames) {
        List<String> labels = new ArrayList<>();
        for (String source : sources) {
            if ("total".equals(source)) {
                labels.add("全部费用");
            } else if (source.startsWith("remainder:")) {
                String origin = source.substring("remainder:".length());
                if ("total".equals(origin) || origin.contains(",")) {
                    labels.add("剩余费用");
                } else {
                    labels.add(feeNames.getOrDefault(origin, origin) + "剩余");
                }
            } else {
                labels.add(feeNames.getOrDefault(source, source));
            }
        }
        return String.join("、", labels);
    }

    private static String describeShareNote(ShareConfig share, BillInput input, boolean allEqualWeights, boolean partial) {
        if (CalculatorConfigValidator.usesStayDays(share.getBasis())) {
            return "按天数 " + input.getOwnerDays() + "/" + input.getTotalDays() + "天";
        }
        if (allEqualWeights && !partial) {
            return "均摊";
        }
        return "按比例";
    }

    private static boolean allSameNonZero(List<BigDecimal> weights) {
        BigDecimal first = null;
        for (BigDecimal w : weights) {
            if (w.signum() <= 0) return false;
            if (first == null) first = w;
            else if (first.compareTo(w) != 0) return false;
        }
        return first != null;
    }

    /** 先向下取整到分，再按小数余数从大到小补分；余数相同按配置顺序。 */
    private static List<BigDecimal> allocate(BigDecimal amount, List<BigDecimal> weights,
                                             BigDecimal denominator, boolean partial) {
        BigDecimal target = partial ? amount.multiply(sum(weights)).divide(denominator, 2, RoundingMode.HALF_UP) : amount;
        List<BigDecimal> parts = new ArrayList<>();
        List<BigDecimal> fractions = new ArrayList<>();
        for (BigDecimal weight : weights) {
            BigDecimal[] split = amount.movePointRight(2).multiply(weight).divideAndRemainder(denominator);
            parts.add(split[0].setScale(0, RoundingMode.UNNECESSARY).movePointLeft(2));
            fractions.add(split[1]);
        }
        int cents = target.subtract(sum(parts)).movePointRight(2).intValueExact();
        List<Integer> order = IntStream.range(0, weights.size()).boxed()
                .sorted(Comparator.<Integer, BigDecimal>comparing(fractions::get).reversed()).toList();
        for (int i = 0; i < cents; i++) {
            int index = order.get(i);
            parts.set(index, parts.get(index).add(CENT));
        }
        return parts;
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal feeOf(String source, Map<String, BigDecimal> fees, Map<String, BigDecimal> remainders) {
        if (source.startsWith("remainder:")) return remainders.remove(source.substring("remainder:".length()));
        if ("total".equals(source)) return fees.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return fees.get(source);
    }
}
