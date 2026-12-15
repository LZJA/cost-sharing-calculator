package com.costsharing.calculator.formula;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 覆盖业务规则、费用守恒和金额边界。李子房主按入住天数占比和总人数承担费用。
 */
class FormulaEngineTest {

    private static BillInput input(String water, String electric, String gas, Integer totalDays, Integer ownerDays) {
        return new BillInput(new BigDecimal(water), new BigDecimal(electric), new BigDecimal(gas), totalDays, ownerDays);
    }

    private static Map<String, BigDecimal> amounts(CalculatorConfig config, String rule, BillInput input) {
        return FormulaEngine.calculate(config, rule, input).stream()
                .collect(Collectors.toMap(ShareResult::getKey, ShareResult::getAmount));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    @Test
    void ownerPaysStayDaysProportionDividedByAllMembers() {
        // total = 300，30 天里住 15 天
        // owner = 300 * (15/30) / 3 = 50.00，剩余 250，两人各 125.00
        BillInput input = input("100", "100", "100", 30, 15);
        Map<String, BigDecimal> got = amounts(DefaultConfigs.lizi(), "默认分账", input);

        BigDecimal total = new BigDecimal("300");
        BigDecimal owner = money(total.multiply(new BigDecimal("0.5")).divide(new BigDecimal("3"), 8, RoundingMode.HALF_UP));
        BigDecimal remaining = total.subtract(owner);
        BigDecimal half = money(remaining.divide(new BigDecimal("2"), 8, RoundingMode.HALF_UP));

        assertEquals(owner, got.get("owner"));
        assertEquals(half, got.get("sister"));
        assertEquals(half, got.get("datou"));
    }

    @Test
    void liziOwnerStaysZeroDays() {
        Map<String, BigDecimal> got = amounts(DefaultConfigs.lizi(), "默认分账",
                input("100", "50", "50", 31, 0));
        assertEquals(new BigDecimal("0.00"), got.get("owner"));
        assertEquals(new BigDecimal("100.00"), got.get("sister"));
        assertEquals(new BigDecimal("100.00"), got.get("datou"));
    }

    @Test
    void geziNormalMatchesBackendService() {
        // 水 40 + 燃气 20 = 60，每人 15；电费 60：李子鸽子各 10，春风橙子各 20
        BillInput input = input("40", "60", "20", null, null);
        Map<String, BigDecimal> got = amounts(DefaultConfigs.gezi(), "普通分账", input);

        assertEquals(new BigDecimal("25.00"), got.get("lizi"));
        assertEquals(new BigDecimal("25.00"), got.get("gezi"));
        assertEquals(new BigDecimal("35.00"), got.get("chunfeng"));
        assertEquals(new BigDecimal("35.00"), got.get("chengzi"));
    }

    @Test
    void geziSpecialHalvesChengziAndSplitsOntoLiziAndGezi() {
        BillInput input = input("40", "60", "20", null, null);
        Map<String, BigDecimal> got = amounts(DefaultConfigs.gezi(), "特殊分账", input);

        // 普通分账后橙子 35，转出一半 17.50，李子和鸽子各加 8.75
        assertEquals(new BigDecimal("33.75"), got.get("lizi"));
        assertEquals(new BigDecimal("33.75"), got.get("gezi"));
        assertEquals(new BigDecimal("35.00"), got.get("chunfeng"));
        assertEquals(new BigDecimal("17.50"), got.get("chengzi"));
    }

    @Test
    void rejectsUnknownStepType() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).getSteps().get(0).setType("eval");
        assertThrows(IllegalArgumentException.class,
                () -> FormulaEngine.calculate(config, "默认分账", input("1", "1", "1", 30, 10)));
    }

    @Test
    void ownerShareTracksMemberCountAndOthersUseConfiguredRatios() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.setMembers(new ArrayList<>(config.getMembers()));
        config.getMembers().add(new MemberConfig("new", "新室友", "👤"));
        config.getRules().get(0).getSteps().get(1).setShares(List.of(
                new ShareConfig("sister", BigDecimal.ONE), new ShareConfig("datou", new BigDecimal("2")),
                new ShareConfig("new", BigDecimal.ONE)));
        Map<String, BigDecimal> got = amounts(config, null, input("320", "0", "0", 30, 15));
        assertEquals(new BigDecimal("40.00"), got.get("owner"));
        assertEquals(new BigDecimal("70.00"), got.get("sister"));
        assertEquals(new BigDecimal("140.00"), got.get("datou"));
        assertEquals(new BigDecimal("70.00"), got.get("new"));
    }

    @Test
    void ownerStaysWholeMonth() {
        Map<String, BigDecimal> got = amounts(DefaultConfigs.lizi(), null, input("300", "0", "0", 30, 30));
        assertEquals(new BigDecimal("100.00"), got.get("owner"));
        assertEquals(new BigDecimal("100.00"), got.get("sister"));
        assertEquals(new BigDecimal("100.00"), got.get("datou"));
    }

    @Test
    void roundingPreservesTotalAndDoesNotAllocateToZeroWeights() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).setSteps(List.of(share("total", false,
                new ShareConfig("owner", BigDecimal.ZERO), new ShareConfig("sister", BigDecimal.ONE),
                new ShareConfig("datou", BigDecimal.ONE))));
        Map<String, BigDecimal> got = amounts(config, null, input("2.01", "0", "0", null, null));
        assertEquals(new BigDecimal("0.00"), got.get("owner"));
        assertEquals(new BigDecimal("1.01"), got.get("sister"));
        assertEquals(new BigDecimal("1.00"), got.get("datou"));
    }

    @Test
    void partialStepKeepsExactHalfCentBeforeRounding() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).getSteps().get(0).getShares().get(0).setBasis(CalculatorConfigValidator.STAY_DAYS);
        Map<String, BigDecimal> got = amounts(config, null, input("6.03", "0", "0", 6, 1));
        assertEquals(new BigDecimal("1.01"), got.get("owner"));
        assertEquals(new BigDecimal("6.03"), got.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void zeroWeightInPartialStepAndTransferStaysZero() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).getSteps().get(0).getShares().get(0).setWeight(BigDecimal.ZERO);
        StepConfig transfer = new StepConfig();
        transfer.setType("transfer");
        transfer.setFrom("sister");
        transfer.setRatio(new BigDecimal("0.5"));
        transfer.setTo(List.of(new ShareConfig("owner", BigDecimal.ZERO), new ShareConfig("datou", BigDecimal.ONE)));
        List<StepConfig> steps = new ArrayList<>(config.getRules().get(0).getSteps());
        steps.add(transfer);
        config.getRules().get(0).setSteps(steps);
        Map<String, BigDecimal> got = amounts(config, null, input("100", "0", "0", 30, 15));
        assertEquals(new BigDecimal("0.00"), got.get("owner"));
        assertEquals(new BigDecimal("25.00"), got.get("sister"));
        assertEquals(new BigDecimal("75.00"), got.get("datou"));
    }

    @Test
    void rejectsDuplicateAndOverlappingSources() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).setSteps(List.of(share("total", false, one()), share("total", false, one())));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(config));
        config.getRules().get(0).setSteps(List.of(share("total", false, one()), share("water", false, one())));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(config));
    }

    @Test
    void rejectsMissingFeesAndUnconsumedOrReusedRemainders() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).setSteps(List.of(share("water", false, one())));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(config));
        CalculatorConfig incomplete = DefaultConfigs.lizi();
        incomplete.getRules().get(0).setSteps(List.of(incomplete.getRules().get(0).getSteps().get(0)));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(incomplete));
        CalculatorConfig reused = DefaultConfigs.lizi();
        List<StepConfig> steps = new ArrayList<>(reused.getRules().get(0).getSteps());
        steps.add(share("remainder:total", false, one()));
        reused.getRules().get(0).setSteps(steps);
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(reused));
    }

    @Test
    void supportsSuccessivePartialStepsOnRemainder() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.getRules().get(0).setSteps(List.of(
                share("total", true, new ShareConfig("owner", new BigDecimal("0.5"))),
                share("remainder:total", true, new ShareConfig("sister", new BigDecimal("0.5"))),
                share("remainder:total", false, new ShareConfig("datou", BigDecimal.ONE))));
        Map<String, BigDecimal> got = amounts(config, null, input("100", "0", "0", null, null));
        assertEquals(new BigDecimal("50.00"), got.get("owner"));
        assertEquals(new BigDecimal("25.00"), got.get("sister"));
        assertEquals(new BigDecimal("25.00"), got.get("datou"));
    }

    @Test
    void rejectsDisabledStayDaysAndInvalidWeightsOrRatios() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.setUseStayDays(false);
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(config));
        config.setUseStayDays(true);
        config.getRules().get(0).getSteps().get(0).getShares().get(0).setWeight(new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(config));
        CalculatorConfig zero = DefaultConfigs.lizi();
        zero.getRules().get(0).setSteps(List.of(share("total", false, new ShareConfig("owner", BigDecimal.ZERO))));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(zero));
        CalculatorConfig gezi = DefaultConfigs.gezi();
        gezi.getRules().get(1).getSteps().get(3).setRatio(new BigDecimal("1.1"));
        assertThrows(IllegalArgumentException.class, () -> CalculatorConfigValidator.validate(gezi));
    }

    @Test
    void randomAmountsAndTinyFeesRemainNonnegativeAndSumExactly() {
        Random random = new Random(1);
        for (int i = 0; i < 400; i++) {
            BigDecimal total = BigDecimal.valueOf(i < 10 ? i : random.nextInt(100000), 2);
            for (CalculatorConfig config : List.of(DefaultConfigs.lizi(), DefaultConfigs.gezi())) {
                for (RuleConfig rule : config.getRules()) {
                    List<ShareResult> result = FormulaEngine.calculate(config, rule.getName(),
                            input(total.toPlainString(), "0", "0", 31, random.nextInt(32)));
                    assertEquals(total, result.stream().map(ShareResult::getAmount).reduce(new BigDecimal("0.00"), BigDecimal::add));
                    result.forEach(share -> org.junit.jupiter.api.Assertions.assertTrue(share.getAmount().signum() >= 0));
                }
            }
        }
    }

    @Test
    void tinyFeesAcrossManyPeopleDoNotCreateNegativeTailAmounts() {
        CalculatorConfig config = DefaultConfigs.lizi();
        config.setMembers(IntStream.range(0, 8)
                .mapToObj(i -> new MemberConfig("m" + i, "人员" + i, "👤")).toList());
        config.getRules().get(0).setSteps(List.of(share("total", false, config.getMembers().stream()
                .map(member -> new ShareConfig(member.getKey(), BigDecimal.ONE)).toArray(ShareConfig[]::new))));
        var got = amounts(config, null, input("0.04", "0", "0", null, null));
        assertEquals(new BigDecimal("0.04"), got.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        got.values().forEach(value -> org.junit.jupiter.api.Assertions.assertTrue(value.signum() >= 0));
    }

    @Test
    void shareDetailsExplainBreakdownAndSumToMemberTotal() {
        List<ShareResult> liziShares = FormulaEngine.calculate(DefaultConfigs.lizi(), "默认分账",
                input("100", "100", "100", 30, 15));
        for (ShareResult share : liziShares) {
            org.junit.jupiter.api.Assertions.assertNotNull(share.getDetails());
            BigDecimal detailSum = share.getDetails().stream()
                    .map(ShareDetail::getAmount)
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
            assertEquals(share.getAmount(), detailSum);
        }
        ShareResult owner = liziShares.stream().filter(s -> "owner".equals(s.getKey())).findFirst().orElseThrow();
        assertEquals("按天数 15/30天", owner.getDetails().get(0).getNote());

        List<ShareResult> geziShares = FormulaEngine.calculate(DefaultConfigs.gezi(), "特殊分账",
                input("40", "60", "20", null, null));
        for (ShareResult share : geziShares) {
            org.junit.jupiter.api.Assertions.assertNotNull(share.getDetails());
            BigDecimal detailSum = share.getDetails().stream()
                    .map(ShareDetail::getAmount)
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
            assertEquals(share.getAmount(), detailSum);
        }
        ShareResult chengzi = geziShares.stream().filter(s -> "chengzi".equals(s.getKey())).findFirst().orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(chengzi.getDetails().stream()
                .anyMatch(d -> d.getAmount().signum() < 0 && d.getLabel().contains("转出")));
    }

    @Test
    void memberDaysSplitsProportionallyByEachMembersDays() {
        CalculatorConfig config = new CalculatorConfig();
        config.setFees(List.of(new FeeConfig("util", "水电", "⚡")));
        config.setMembers(List.of(
                new MemberConfig("a", "张三", "👤"),
                new MemberConfig("b", "李四", "🌸"),
                new MemberConfig("c", "王五", "🐻")));
        config.setUseMemberDays(true);
        StepConfig step = new StepConfig();
        step.setType("share");
        step.setSource("total");
        step.setPartial(false);
        step.setShares(List.of(
                new ShareConfig("a", BigDecimal.ONE, CalculatorConfigValidator.MEMBER_DAYS),
                new ShareConfig("b", BigDecimal.ONE, CalculatorConfigValidator.MEMBER_DAYS),
                new ShareConfig("c", BigDecimal.ONE, CalculatorConfigValidator.MEMBER_DAYS)));
        RuleConfig rule = new RuleConfig();
        rule.setName("按人天");
        rule.setSteps(List.of(step));
        config.setRules(List.of(rule));

        // 30 + 20 + 10 = 60 人天，总计 600 元 -> 300 / 200 / 100
        BillInput input = new BillInput(null, null, null, 30, null,
                Map.of("util", new BigDecimal("600")),
                Map.of("a", 30, "b", 20, "c", 10));
        List<ShareResult> results = FormulaEngine.calculate(config, "按人天", input);
        assertEquals(new BigDecimal("300.00"), results.get(0).getAmount());
        assertEquals(new BigDecimal("200.00"), results.get(1).getAmount());
        assertEquals(new BigDecimal("100.00"), results.get(2).getAmount());
        assertEquals("住 30 天", results.get(0).getDetails().get(0).getNote());
    }

    @Test
    void fixedAmountDeductionHandlesNormalAndCappedTotal() {
        CalculatorConfig config = new CalculatorConfig();
        config.setFees(List.of(new FeeConfig("rent", "房租车位", "🏠")));
        config.setMembers(List.of(
                new MemberConfig("a", "张三", "👤"),
                new MemberConfig("b", "李四", "🌸")));
        StepConfig fixedStep = new StepConfig();
        fixedStep.setType("share");
        fixedStep.setSource("total");
        fixedStep.setPartial(true);
        fixedStep.setShares(List.of(
                new ShareConfig("a", new BigDecimal("200"), CalculatorConfigValidator.FIXED_AMOUNT)));
        StepConfig restStep = share("remainder:total", false,
                new ShareConfig("a", BigDecimal.ONE),
                new ShareConfig("b", BigDecimal.ONE));
        RuleConfig rule = new RuleConfig();
        rule.setName("先扣车位");
        rule.setSteps(List.of(fixedStep, restStep));
        config.setRules(List.of(rule));

        // 1. 总额 1000：张三先固定承担 200，剩余 800 两人平分各 400 -> 张三 600，李四 400
        List<ShareResult> normal = FormulaEngine.calculate(config, "先扣车位",
                new BillInput(Map.of("rent", new BigDecimal("1000")), null, null));
        assertEquals(new BigDecimal("600.00"), normal.get(0).getAmount());
        assertEquals(new BigDecimal("400.00"), normal.get(1).getAmount());
        assertEquals("固定承担", normal.get(0).getDetails().get(0).getNote());

        // 2. 总额仅 120（低于固定 200）：张三封顶 120，李四 0，费用守恒不出现负数
        List<ShareResult> capped = FormulaEngine.calculate(config, "先扣车位",
                new BillInput(Map.of("rent", new BigDecimal("120")), null, null));
        assertEquals(new BigDecimal("120.00"), capped.get(0).getAmount());
        assertEquals(new BigDecimal("0.00"), capped.get(1).getAmount());
    }

    private static ShareConfig one() {
        return new ShareConfig("owner", BigDecimal.ONE);
    }

    private static StepConfig share(String source, boolean partial, ShareConfig... shares) {
        StepConfig step = new StepConfig();
        step.setType("share");
        step.setSource(source);
        step.setPartial(partial);
        step.setShares(List.of(shares));
        return step;
    }
}
