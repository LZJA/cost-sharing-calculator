/** 人员标识和规则编辑器的配置选项。金额统一由后端 FormulaEngine 计算。 */

let keySeed = 0;

/** 生成稳定的人员标识，改名字不会变。 */
export function createMemberKey() {
  keySeed += 1;
  return `m${Date.now().toString(36)}${keySeed}`;
}

export function createFeeKey() {
  keySeed += 1;
  return `f${Date.now().toString(36)}${keySeed}`;
}

export function getFeeDefinitions(config) {
  return config?.fees ?? [
    { key: "water", name: "水费", emoji: "💧" },
    { key: "electric", name: "电费", emoji: "⚡" },
    { key: "gas", name: "燃气费", emoji: "🔥" },
  ];
}

export function getBillFees(bill) {
  if (Array.isArray(bill?.fees)) return bill.fees;
  const fields = { water: "waterBill", electric: "electricBill", gas: "gasBill" };
  return getFeeDefinitions(null).map((fee) => ({ ...fee, amount: Number(bill?.[fields[fee.key]]) || 0 }));
}

export function getFeeAmounts(config, values) {
  return Object.fromEntries(getFeeDefinitions(config).map((fee) => [fee.key, Number(values?.[fee.key]) || 0]));
}

export function getFeeSources(config) {
  const fees = getFeeDefinitions(config);
  return [
    { value: "total", label: "总费用" },
    ...fees.map((fee) => ({ value: fee.key, label: fee.name || "未命名费用" })),
    { value: "remainder:total", label: "上一步剩下的总费用" },
    ...fees.map((fee) => ({ value: `remainder:${fee.key}`, label: `上一步剩下的${fee.name || "费用"}` })),
  ];
}

export function getDayLabels(config) {
  return {
    total: config?.dayLabels?.total || "周期总天数",
    counted: config?.dayLabels?.counted || "参与天数",
  };
}

/** 生成适合直接粘贴到微信群的对账文本。 */
export function buildBillShareText(bill, options = {}) {
  if (!bill) return "";
  const calcName = String(options.calculatorName || bill.calculatorName || "分账账单").trim();
  const period = bill.year && bill.month
    ? `${bill.year}年${bill.month}月`
    : (bill.month ? `${bill.month}月` : "本次");
  const lines = [`【${calcName} · ${period}分账明细】`];
  const meta = [];
  if (bill.ruleName) meta.push(`方案：${bill.ruleName}`);
  if (bill.totalDays) meta.push(`天数：${bill.ownerDays ?? 0}/${bill.totalDays}天`);
  if (meta.length) lines.push(meta.join(" | "));

  const fees = getBillFees(bill).filter((f) => Number(f?.amount || 0) > 0);
  if (fees.length) {
    lines.push("—— 费用明细 ——");
    fees.forEach((f) => {
      lines.push(`${f.emoji || "·"} ${f.name}：¥${Number(f.amount || 0).toFixed(2)}`);
    });
  }
  lines.push(`合计：¥${Number(bill.totalAmount || 0).toFixed(2)}`);

  const shares = Array.isArray(bill.shares) ? bill.shares : [];
  if (shares.length) {
    lines.push("—— 每人应付 ——");
    shares.forEach((s) => {
      const amt = Number(s?.amount || 0).toFixed(2);
      const base = `${s.name}：¥${amt}`;
      const details = Array.isArray(s?.details) ? s.details.filter((d) => Number(d?.amount || 0) !== 0) : [];
      if (details.length > 1) {
        const sub = details.map((d) => {
          const val = Number(d.amount || 0);
          return `${d.label}${val < 0 ? "-" : ""}¥${Math.abs(val).toFixed(2)}`;
        }).join(" + ").replace(/\+ ([^¥]*)-¥/g, "- $1¥");
        lines.push(`${base}（${sub}）`);
      } else {
        lines.push(base);
      }
    });
  }

  const transfers = Array.isArray(bill.transfers) ? bill.transfers : [];
  if (transfers.length) {
    lines.push("—— 转账指引 ——");
    transfers.forEach((t) => {
      const done = t.paid ? "（已结清）" : "";
      lines.push(`${t.fromName} → ${t.toName}：¥${Number(t.amount || 0).toFixed(2)}${done}`);
    });
  }

  const note = String(bill.note || "").trim();
  if (note) {
    lines.push(`备注：${note}`);
  }
  return lines.join("\n");
}

/** 前端即时试算最小净转账方案（与后端 TransferCalculator 保持完全一致，支持按成员直接汇总的 paidAmounts）。 */
export function computeTransfersPreview(shares, fees, payers, paidAmounts = null) {
  const hasPaidAmounts = paidAmounts && typeof paidAmounts === "object" && Object.keys(paidAmounts).length > 0;
  const hasPayers = payers && typeof payers === "object" && Object.keys(payers).length > 0;
  if (!hasPaidAmounts && !hasPayers) return [];
  if (!Array.isArray(shares) || !shares.length) return [];
  const names = new Map();
  const netCents = new Map();
  shares.forEach((s) => {
    if (!s?.key) return;
    names.set(s.key, s.name || s.key);
    netCents.set(s.key, -Math.round(Number(s.amount || 0) * 100));
  });

  let paidTotal = 0;
  if (hasPaidAmounts) {
    Object.entries(paidAmounts).forEach(([memberKey, rawAmt]) => {
      const cents = Math.round(Number(rawAmt || 0) * 100);
      if (cents <= 0 || !netCents.has(memberKey)) return;
      netCents.set(memberKey, netCents.get(memberKey) + cents);
      paidTotal += cents;
    });
  } else if (Array.isArray(fees)) {
    const defaultPayer = payers["*"] || "";
    fees.forEach((f) => {
      const cents = Math.round(Number(f?.amount || 0) * 100);
      if (cents <= 0) return;
      const payer = payers[f.key] || defaultPayer;
      if (!payer || !netCents.has(payer)) return;
      netCents.set(payer, netCents.get(payer) + cents);
      paidTotal += cents;
    });
  }
  if (paidTotal <= 0) return [];

  const creditors = [];
  const debtors = [];
  netCents.forEach((val, key) => {
    if (val > 0) creditors.push({ key, cents: val });
    else if (val < 0) debtors.push({ key, cents: -val });
  });
  creditors.sort((a, b) => b.cents - a.cents);
  debtors.sort((a, b) => b.cents - a.cents);

  const transfers = [];
  let i = 0;
  let j = 0;
  while (i < debtors.length && j < creditors.length) {
    const move = Math.min(debtors[i].cents, creditors[j].cents);
    if (move > 0) {
      transfers.push({
        id: `${debtors[i].key}->${creditors[j].key}`,
        fromKey: debtors[i].key,
        fromName: names.get(debtors[i].key) || debtors[i].key,
        toKey: creditors[j].key,
        toName: names.get(creditors[j].key) || creditors[j].key,
        amount: Number((move / 100).toFixed(2)),
        paid: false,
        paidAt: null,
      });
    }
    debtors[i].cents -= move;
    creditors[j].cents -= move;
    if (debtors[i].cents === 0) i += 1;
    if (creditors[j].cents === 0) j += 1;
  }
  return transfers;
}

export function emptyCalculatorConfig() {
  const first = createMemberKey();
  const second = createMemberKey();
  return {
    fees: [{ key: createFeeKey(), name: "费用", emoji: "💰" }],
    useStayDays: false,
    useMemberDays: false,
    dayLabels: getDayLabels(null),
    members: [
      { key: first, name: "", emoji: "👤" },
      { key: second, name: "", emoji: "👤" },
    ],
    rules: [
      {
        name: "默认分账",
        steps: [
          {
            type: "share",
            source: "total",
            partial: false,
            shares: [
              { member: first, weight: 1 },
              { member: second, weight: 1 },
            ],
          },
        ],
      },
    ],
  };
}
