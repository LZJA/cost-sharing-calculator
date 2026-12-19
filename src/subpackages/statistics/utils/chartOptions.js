const DEFAULT_COLORS = ["#ff6b9d", "#4ecdc4", "#ffd166", "#6bcf7f", "#7c83fd", "#ff9f43"];

function resolvePalette(themeOpts = {}) {
  const isDark = Boolean(themeOpts?.isDark);
  const accent = themeOpts?.accentColor || "#ff6b9d";
  return {
    isDark,
    accent,
    tooltipBg: isDark ? "rgba(15, 23, 42, 0.94)" : "rgba(255, 255, 255, 0.98)",
    tooltipBorder: isDark ? "rgba(148, 163, 184, 0.25)" : "#e8f0f5",
    tooltipText: isDark ? "#f1f5f9" : "#334e68",
    legendText: themeOpts?.textSub || (isDark ? "#cbd5e1" : "#5a7c9a"),
    axisLine: isDark ? "rgba(148, 163, 184, 0.22)" : "#e8f0f5",
    splitLine: isDark ? "rgba(148, 163, 184, 0.14)" : "#eef3f7",
    axisLabel: themeOpts?.textMuted || (isDark ? "#94a3b8" : "#7c95aa"),
    pieBorder: isDark ? "rgba(15, 23, 42, 0.85)" : "#fff",
    labelLine: isDark ? "rgba(148, 163, 184, 0.55)" : "#9cb0c2",
    shadowPointer: isDark ? "rgba(255, 255, 255, 0.08)" : "rgba(90, 124, 154, 0.08)",
  };
}

function formatTooltipLines(params) {
  if (!Array.isArray(params) || params.length === 0) return "";
  let result = `${params[0].name || ""}\n`;
  for (let i = 0; i < params.length; i++) {
    const item = params[i];
    const num = Number(item?.value || 0);
    const val = Number.isFinite(num) ? num.toFixed(2) : "0.00";
    result += `${item.marker || ""}${item.seriesName || ""}: ¥${val}\n`;
  }
  return result.trim();
}

function baseAxisTooltip(palette) {
  return {
    trigger: "axis",
    triggerOn: "mousemove|click",
    confine: true,
    transitionDuration: 0,
    backgroundColor: palette.tooltipBg,
    borderColor: palette.tooltipBorder,
    borderWidth: 1,
    padding: [8, 10],
    textStyle: {
      color: palette.tooltipText,
      fontSize: 12,
    },
    axisPointer: {
      type: "line",
      animation: false,
      lineStyle: {
        color: palette.accent,
        opacity: 0.55,
        width: 1,
        type: "dashed",
      },
    },
    formatter: formatTooltipLines,
  };
}

function baseLegend(names, palette) {
  return {
    type: names.length > 4 ? "scroll" : "plain",
    top: 6,
    left: "center",
    itemWidth: 12,
    itemHeight: 8,
    textStyle: {
      color: palette.legendText,
      fontSize: 11,
    },
    pageTextStyle: {
      color: palette.axisLabel,
    },
    data: names,
  };
}

function baseXAxis(categories, boundaryGap = true, palette) {
  return {
    type: "category",
    data: categories,
    boundaryGap,
    axisLine: {
      lineStyle: { color: palette.axisLine },
    },
    axisTick: { show: false },
    axisLabel: {
      color: palette.axisLabel,
      fontSize: 11,
      interval: "auto",
      rotate: categories.length > 7 ? 28 : 0,
    },
  };
}

function baseYAxis(palette) {
  return {
    type: "value",
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: {
      lineStyle: { color: palette.splitLine, type: "dashed" },
    },
    axisLabel: {
      color: palette.axisLabel,
      fontSize: 11,
    },
  };
}

export function buildLineChartOption(data, themeOpts = {}) {
  if (!data || !Array.isArray(data.categories) || !Array.isArray(data.series)) {
    return {};
  }
  const palette = resolvePalette(themeOpts);
  const categories = data.categories;
  const series = data.series;
  return {
    animation: false,
    animationDuration: 0,
    animationDurationUpdate: 0,
    backgroundColor: "transparent",
    grid: {
      top: 44,
      left: 10,
      right: 12,
      bottom: categories.length > 7 ? 26 : 14,
      containLabel: true,
    },
    tooltip: baseAxisTooltip(palette),
    legend: baseLegend(series.map((s) => s.name), palette),
    xAxis: baseXAxis(categories, false, palette),
    yAxis: baseYAxis(palette),
    series: series.map((s, index) => {
      const color = s.color || DEFAULT_COLORS[index % DEFAULT_COLORS.length];
      return {
        name: s.name,
        type: "line",
        smooth: true,
        sampling: "lttb",
        data: s.data || [],
        lineStyle: { width: 2, color },
        itemStyle: { color },
        symbol: "circle",
        symbolSize: 5,
        showSymbol: categories.length <= 12,
      };
    }),
    color: DEFAULT_COLORS,
  };
}

export function buildBarChartOption(data, themeOpts = {}) {
  if (!data || !Array.isArray(data.categories) || !Array.isArray(data.series)) {
    return {};
  }
  const palette = resolvePalette(themeOpts);
  const categories = data.categories;
  const series = data.series;
  const barColors = ["#4ecdc4", "#ffd166", "#ff6b9d", "#6bcf7f", "#7c83fd"];
  return {
    animation: false,
    animationDuration: 0,
    animationDurationUpdate: 0,
    backgroundColor: "transparent",
    grid: {
      top: 44,
      left: 10,
      right: 12,
      bottom: categories.length > 7 ? 26 : 14,
      containLabel: true,
    },
    tooltip: {
      ...baseAxisTooltip(palette),
      axisPointer: {
        type: "shadow",
        animation: false,
        shadowStyle: { color: palette.shadowPointer },
      },
    },
    legend: baseLegend(series.map((s) => s.name), palette),
    xAxis: baseXAxis(categories, true, palette),
    yAxis: baseYAxis(palette),
    series: series.map((s, index) => {
      const color = s.color || barColors[index % barColors.length];
      return {
        name: s.name,
        type: "bar",
        barMaxWidth: 22,
        data: s.data || [],
        itemStyle: {
          color,
          borderRadius: [4, 4, 0, 0],
        },
      };
    }),
    color: barColors,
  };
}

export function buildPieChartOption(data, themeOpts = {}) {
  if (!data || !Array.isArray(data.series)) {
    return {};
  }
  const palette = resolvePalette(themeOpts);
  const series = data.series;
  const pieColors = series.map(
    (s, idx) => s.color || DEFAULT_COLORS[idx % DEFAULT_COLORS.length],
  );
  return {
    animation: false,
    animationDuration: 0,
    animationDurationUpdate: 0,
    backgroundColor: "transparent",
    tooltip: {
      trigger: "item",
      triggerOn: "mousemove|click",
      confine: true,
      transitionDuration: 0,
      backgroundColor: palette.tooltipBg,
      borderColor: palette.tooltipBorder,
      borderWidth: 1,
      padding: [8, 10],
      textStyle: {
        color: palette.tooltipText,
        fontSize: 12,
      },
      formatter: (item) => {
        const val = Number(item?.value || 0).toFixed(2);
        const pct = item?.percent != null ? `${item.percent}%` : "";
        return `${item?.name || ""}: ¥${val}${pct ? ` (${pct})` : ""}`;
      },
    },
    legend: {
      type: series.length > 5 ? "scroll" : "plain",
      orient: "horizontal",
      bottom: 4,
      left: "center",
      itemWidth: 12,
      itemHeight: 8,
      textStyle: {
        color: palette.legendText,
        fontSize: 11,
      },
      pageTextStyle: {
        color: palette.axisLabel,
      },
      data: series.map((s) => s.name),
    },
    series: [
      {
        type: "pie",
        radius: ["40%", "64%"],
        center: ["50%", "44%"],
        itemStyle: {
          borderColor: palette.pieBorder,
          borderWidth: 2,
        },
        label: {
          show: true,
          position: "outside",
          formatter: "{b}\n{d}%",
          color: palette.legendText,
          fontSize: 11,
        },
        labelLine: {
          show: true,
          length: 12,
          length2: 8,
          lineStyle: { color: palette.labelLine },
        },
        data: series.map((s, index) => ({
          value: s.data,
          name: s.name,
          itemStyle: { color: pieColors[index] },
        })),
      },
    ],
    color: pieColors,
  };
}

export function buildComboChartOption(data, themeOpts = {}) {
  if (!data || !Array.isArray(data.categories) || !Array.isArray(data.series)) {
    return {};
  }
  const palette = resolvePalette(themeOpts);
  const categories = data.categories;
  const series = data.series;
  return {
    animation: false,
    animationDuration: 0,
    animationDurationUpdate: 0,
    backgroundColor: "transparent",
    grid: {
      top: 44,
      left: 10,
      right: 12,
      bottom: categories.length > 7 ? 26 : 14,
      containLabel: true,
    },
    tooltip: baseAxisTooltip(palette),
    legend: baseLegend(series.map((s) => s.name), palette),
    xAxis: baseXAxis(categories, true, palette),
    yAxis: baseYAxis(palette),
    series: series.map((s, index) => {
      if (s.type === "line") {
        const color = s.color || "#4ecdc4";
        return {
          name: s.name,
          type: "line",
          smooth: true,
          sampling: "lttb",
          data: s.data || [],
          z: 2,
          lineStyle: { width: 2, color },
          itemStyle: { color },
          symbol: "circle",
          symbolSize: 5,
          showSymbol: false,
        };
      }
      const color = s.color || DEFAULT_COLORS[index % DEFAULT_COLORS.length];
      return {
        name: s.name,
        type: "bar",
        barMaxWidth: 22,
        data: s.data || [],
        z: 1,
        itemStyle: {
          color,
          borderRadius: [4, 4, 0, 0],
        },
      };
    }),
    color: DEFAULT_COLORS,
  };
}
