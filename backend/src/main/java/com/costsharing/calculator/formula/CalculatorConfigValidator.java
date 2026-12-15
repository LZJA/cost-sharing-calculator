package com.costsharing.calculator.formula;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 校验整条规则的费用流向，避免重复计费、漏分和无法填写的输入。 */
public final class CalculatorConfigValidator {
    public static final String STAY_DAYS = "days/totalDays";
    public static final String STAY_DAYS_PER_MEMBER = "days/totalDays/memberCount";
    public static final String MEMBER_DAYS = "memberDays";
    public static final String FIXED_AMOUNT = "fixed";

    private CalculatorConfigValidator() {}

    public static boolean usesStayDays(String basis) {
        return STAY_DAYS.equals(basis) || STAY_DAYS_PER_MEMBER.equals(basis);
    }

    public static boolean usesMemberDays(String basis) {
        return MEMBER_DAYS.equals(basis);
    }

    public static boolean isFixedAmount(String basis) {
        return FIXED_AMOUNT.equals(basis);
    }

    public static void validate(CalculatorConfig config) {
        require(config != null && config.getMembers() != null && config.getMembers().size() >= 2,
                "至少需要两名人员");
        List<FeeConfig> fees = FeeCatalog.definitions(config);
        if (Boolean.TRUE.equals(config.getUseStayDays()) && config.getDayLabels() != null) {
            for (String label : List.of("total", "counted")) {
                require(config.getDayLabels().get(label) != null && !config.getDayLabels().get(label).isBlank(), "天数字段名称不能为空");
            }
        }
        require(!fees.isEmpty(), "至少需要一项费用");
        Set<String> feeKeys = new HashSet<>();
        Set<String> feeNames = new HashSet<>();
        for (FeeConfig fee : fees) {
            require(fee != null && fee.getKey() != null && fee.getKey().matches("[a-zA-Z0-9_-]+")
                    && !"total".equals(fee.getKey()), "费用缺少有效标识");
            require(feeKeys.add(fee.getKey()), "费用标识重复: " + fee.getKey());
            require(fee.getName() != null && !fee.getName().isBlank(), "费用名称不能为空");
            require(feeNames.add(fee.getName().trim()), "费用名称不能重复: " + fee.getName());
        }
        Set<String> keys = new HashSet<>();
        for (MemberConfig member : config.getMembers()) {
            require(member != null && member.getKey() != null && !member.getKey().isBlank(), "人员缺少标识");
            require(member.getName() != null && !member.getName().isBlank(), "人员名字不能为空");
            require(keys.add(member.getKey()), "人员标识重复: " + member.getKey());
        }
        require(config.getRules() != null && !config.getRules().isEmpty(), "至少需要一条分账规则");
        Set<String> names = new HashSet<>();
        for (RuleConfig rule : config.getRules()) {
            require(rule != null && rule.getName() != null && !rule.getName().isBlank(), "规则名字不能为空");
            require(names.add(rule.getName().trim()), "规则名字重复: " + rule.getName());
            require(rule.getSteps() != null && !rule.getSteps().isEmpty(), "规则「" + rule.getName() + "」没有任何步骤");
            validateSteps(config, rule, keys, feeKeys);
        }
    }

    private static void validateSteps(CalculatorConfig config, RuleConfig rule, Set<String> keys, Set<String> fees) {
        Set<String> claimed = new HashSet<>();
        Set<String> remainders = new HashSet<>();
        Set<String> zeroRemainders = new HashSet<>();
        for (StepConfig step : rule.getSteps()) {
            require(step != null && step.getType() != null, "规则步骤缺少类型");
            if ("transfer".equals(step.getType())) {
                require(keys.contains(step.getFrom()), "转出人不存在: " + step.getFrom());
                BigDecimal ratio = step.getRatio() == null ? BigDecimal.ONE : step.getRatio();
                require(ratio.signum() >= 0 && ratio.compareTo(BigDecimal.ONE) <= 0, "转出比例必须在 0 到 1 之间");
                require(validateShares(config, step.getTo(), keys, false).signum() > 0, "接收份额合计必须大于 0");
                continue;
            }
            require("share".equals(step.getType()), "不认识的规则步骤: " + step.getType());
            boolean zeroSource = true;
            for (String source : StepSources.of(step)) {
                if (source.startsWith("remainder:")) {
                    String origin = source.substring("remainder:".length());
                    require(remainders.remove(origin), "没有可用的剩余费用，或已在其他步骤分配，请检查前后步骤");
                    zeroSource &= zeroRemainders.remove(origin);
                } else {
                    require("total".equals(source) || fees.contains(source), "费用来源不存在或已删除，请重新选择");
                    Set<String> sources = "total".equals(source) ? fees : Set.of(source);
                    for (String fee : sources) {
                        String name = FeeCatalog.definitions(config).stream().filter(item -> fee.equals(item.getKey()))
                                .findFirst().orElseThrow().getName();
                        require(claimed.add(fee), "「" + name + "」已在前面的步骤分配，不能重复选择");
                    }
                    zeroSource = false;
                }
            }
            boolean hasFixed = step.getShares() != null
                    && step.getShares().stream().anyMatch(s -> s != null && isFixedAmount(s.getBasis()));
            boolean hasMemberDays = step.getShares() != null
                    && step.getShares().stream().anyMatch(s -> s != null && usesMemberDays(s.getBasis()));
            if (hasFixed) {
                require(Boolean.TRUE.equals(step.getPartial()), "固定金额优先承担步骤必须设置为先分出一部分，剩余金额由后续步骤分摊");
                require(step.getShares().stream().allMatch(s -> s != null && isFixedAmount(s.getBasis())),
                        "固定金额步骤中所有成员的份额都必须为固定金额");
            }
            if (hasMemberDays) {
                require(!Boolean.TRUE.equals(step.getPartial()), "按每人入住天数分摊必须全部分完，不能设为只取一部分");
                require(step.getShares().stream().allMatch(s -> s != null && usesMemberDays(s.getBasis())),
                        "按每人入住天数分摊时，同一步骤内所有成员都需按各自天数计算");
            }
            BigDecimal sum = validateShares(config, step.getShares(), keys, true);
            if (Boolean.TRUE.equals(step.getPartial())) {
                if (!hasFixed) {
                    require(sum.compareTo(BigDecimal.valueOf(config.getMembers().size())) <= 0, "只取一部分时，份额合计不能超过 1");
                }
                String origin = StepSources.origin(step);
                remainders.add(origin);
                // 固定百分比已经合计 100% 时，不要求再添加一个分配 0 元的步骤；固定金额扣完后可能有余款，需继续分配。
                if (!hasFixed && (zeroSource || (sum.compareTo(BigDecimal.valueOf(config.getMembers().size())) == 0
                        && step.getShares().stream().noneMatch(share -> usesStayDays(share.getBasis()))))) {
                    zeroRemainders.add(origin);
                }
            } else {
                require(sum.signum() > 0, "完整分摊的份额合计必须大于 0");
            }
        }
        remainders.removeAll(zeroRemainders);
        require(remainders.isEmpty(), "规则「" + rule.getName() + "」还有剩余费用，请添加分摊剩余费用的步骤");
        require(claimed.containsAll(fees), "规则「" + rule.getName() + "」需分摊总费用，或覆盖全部费用项");
    }

    private static BigDecimal validateShares(CalculatorConfig config, List<ShareConfig> shares,
                                            Set<String> keys, boolean allowDays) {
        require(shares != null && !shares.isEmpty(), "步骤没有分配对象");
        BigDecimal sum = BigDecimal.ZERO;
        for (ShareConfig share : shares) {
            require(share != null && keys.contains(share.getMember()), "规则引用了不存在的人员");
            String basis = share.getBasis();
            boolean days = usesStayDays(basis);
            boolean memberDays = usesMemberDays(basis);
            boolean fixed = isFixedAmount(basis);
            require(basis == null || basis.isBlank() || (allowDays && (days || memberDays || fixed)),
                    "不认识的份额计算方式: " + basis);
            require(!days || Boolean.TRUE.equals(config.getUseStayDays()), "规则按天数比例分摊，请启用天数比例");
            require(!memberDays || Boolean.TRUE.equals(config.getUseMemberDays()), "规则按每人各自入住天数分摊，请启用每人天数设置");
            BigDecimal weight = share.getWeight();
            if (weight == null && (days || memberDays || !allowDays)) weight = BigDecimal.ONE;
            require(weight != null && weight.signum() >= 0, "份额必须为非负数");
            // 用总人数作为共同分母，精确比较部分分摊在住满整月时的最大比例。
            if (!STAY_DAYS_PER_MEMBER.equals(basis) && !fixed) {
                weight = weight.multiply(BigDecimal.valueOf(config.getMembers().size()));
            }
            sum = sum.add(weight);
        }
        return sum;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
