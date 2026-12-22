package com.costsharing.calculator.ledger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 零外部依赖的标准 OOXML (.xlsx) Excel 生成器。
 * 生成包含「账单明细」与「收支汇总」两个工作表的原生 Excel 文件，兼容 Microsoft Excel、WPS、Numbers 及微信内置预览。
 */
public final class LedgerExcelBuilder {

    private LedgerExcelBuilder() {}

    public static byte[] build(
            String bookName,
            String periodLabel,
            List<LedgerEntry> entries,
            List<LedgerDtos.CategoryStat> expenseCategories,
            List<LedgerDtos.MemberStat> memberStats,
            boolean personal) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            writeEntry(zos, "[Content_Types].xml", contentTypesXml());
            writeEntry(zos, "_rels/.rels", rootRelsXml());
            writeEntry(zos, "xl/workbook.xml", workbookXml());
            writeEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml());
            writeEntry(zos, "xl/styles.xml", stylesXml());
            writeEntry(zos, "xl/worksheets/sheet1.xml", buildDetailSheet(bookName, periodLabel, entries));
            writeEntry(zos, "xl/worksheets/sheet2.xml", buildSummarySheet(
                    bookName, periodLabel, entries, expenseCategories, memberStats, personal));
            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成 Excel 文件失败", e);
        }
    }

    private static void writeEntry(ZipOutputStream zos, String name, String xml) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(xml.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String buildDetailSheet(String bookName, String periodLabel, List<LedgerEntry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<cols>");
        double[] widths = {14, 8, 12, 12, 22, 13, 12, 12, 12, 20, 12, 26};
        for (int i = 0; i < widths.length; i++) {
            sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                    .append("\" width=\"").append(widths[i]).append("\" customWidth=\"1\"/>");
        }
        sb.append("</cols>");
        sb.append("<sheetData>");

        int row = 1;
        // 标题行
        sb.append("<row r=\"").append(row).append("\" ht=\"24\" customHeight=\"1\">");
        appendTextCell(sb, 1, row, (bookName == null ? "记账本" : bookName) + " · " + periodLabel + " 账单明细", 6);
        sb.append("</row>");
        row++;

        // 表头行
        String[] headers = {"日期", "类型", "一级大类", "二级分类", "事项", "金额(元)", "支付方式", "记账人", "录入方式", "分账状态", "统计状态", "备注"};
        sb.append("<row r=\"").append(row).append("\" ht=\"22\" customHeight=\"1\">");
        for (int c = 0; c < headers.length; c++) {
            appendTextCell(sb, c + 1, row, headers[c], 1);
        }
        sb.append("</row>");
        row++;

        BigDecimal totalExpense = BigDecimal.ZERO;
        BigDecimal totalIncome = BigDecimal.ZERO;
        for (LedgerEntry e : entries) {
            boolean isIncome = LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType());
            BigDecimal baseAmt = isIncome
                    ? e.getAmount()
                    : (e.getEffectiveAmount() != null ? e.getEffectiveAmount() : e.effectiveBookAmount());
            BigDecimal amt = (baseAmt == null ? BigDecimal.ZERO : baseAmt).setScale(2, RoundingMode.HALF_UP);
            if (!e.isExcludedFromSummary()) {
                if (isIncome) totalIncome = totalIncome.add(amt);
                else totalExpense = totalExpense.add(amt);
            }

            String splitStatus = (e.getLinkedBillId() != null || e.hasSplitShares())
                    ? ("已分账" + (e.getLinkedCalculatorName() != null ? "(" + e.getLinkedCalculatorName() + ")" : ""))
                    : "未分账";
            String statStatus = e.isExcludedFromSummary()
                    ? "不计入收支"
                    : (e.isExcludedFromBudget() ? "不计入预算" : "正常");

            sb.append("<row r=\"").append(row).append("\">");
            appendTextCell(sb, 1, row, e.getEntryDate() != null ? e.getEntryDate().toString() : "", 2);
            appendTextCell(sb, 2, row, isIncome ? "收入" : "支出", 2);
            appendTextCell(sb, 3, row, safe(e.getParentCategoryName()), 2);
            appendTextCell(sb, 4, row, safe(e.getCategoryName()), 2);
            appendTextCell(sb, 5, row, safe(e.getTitle()), 2);
            appendNumberCell(sb, 6, row, isIncome ? amt : amt.negate(), isIncome ? 5 : 4);
            appendTextCell(sb, 7, row, safe(e.getPaymentMethod()), 2);
            appendTextCell(sb, 8, row, safe(e.getRecorderName()), 2);
            appendTextCell(sb, 9, row, sourceLabel(e.getSourceType()), 2);
            appendTextCell(sb, 10, row, splitStatus, 2);
            appendTextCell(sb, 11, row, statStatus, 2);
            appendTextCell(sb, 12, row, safe(e.getNote()), 2);
            sb.append("</row>");
            row++;
        }

        // 底部汇总行
        row++;
        sb.append("<row r=\"").append(row).append("\" ht=\"22\" customHeight=\"1\">");
        appendTextCell(sb, 1, row, "合计", 6);
        appendTextCell(sb, 2, row, "共 " + entries.size() + " 笔", 6);
        appendTextCell(sb, 3, row, "总支出", 6);
        appendNumberCell(sb, 4, row, totalExpense.setScale(2, RoundingMode.HALF_UP), 4);
        appendTextCell(sb, 5, row, "总收入", 6);
        appendNumberCell(sb, 6, row, totalIncome.setScale(2, RoundingMode.HALF_UP), 5);
        appendTextCell(sb, 7, row, "结余", 6);
        appendNumberCell(sb, 8, row, totalIncome.subtract(totalExpense).setScale(2, RoundingMode.HALF_UP), 3);
        sb.append("</row>");

        sb.append("</sheetData>");
        sb.append("<mergeCells count=\"1\"><mergeCell ref=\"A1:L1\"/></mergeCells>");
        sb.append("</worksheet>");
        return sb.toString();
    }

    private static String buildSummarySheet(
            String bookName,
            String periodLabel,
            List<LedgerEntry> entries,
            List<LedgerDtos.CategoryStat> expenseCategories,
            List<LedgerDtos.MemberStat> memberStats,
            boolean personal) {
        BigDecimal totalExpense = BigDecimal.ZERO;
        BigDecimal totalIncome = BigDecimal.ZERO;
        for (LedgerEntry e : entries) {
            if (e.isExcludedFromSummary()) continue;
            boolean isIncome = LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType());
            BigDecimal raw = isIncome
                    ? e.getAmount()
                    : (e.getEffectiveAmount() != null ? e.getEffectiveAmount() : e.effectiveBookAmount());
            BigDecimal amt = raw == null ? BigDecimal.ZERO : raw;
            if (isIncome) totalIncome = totalIncome.add(amt);
            else totalExpense = totalExpense.add(amt);
        }
        BigDecimal balance = totalIncome.subtract(totalExpense);

        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<cols>");
        double[] widths = {18, 16, 14, 14};
        for (int i = 0; i < widths.length; i++) {
            sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                    .append("\" width=\"").append(widths[i]).append("\" customWidth=\"1\"/>");
        }
        sb.append("</cols>");
        sb.append("<sheetData>");

        int row = 1;
        sb.append("<row r=\"").append(row).append("\" ht=\"24\" customHeight=\"1\">");
        appendTextCell(sb, 1, row, (bookName == null ? "记账本" : bookName) + " · " + periodLabel + " 收支汇总", 6);
        sb.append("</row>");
        row += 2;

        // 概览表
        sb.append("<row r=\"").append(row).append("\">");
        appendTextCell(sb, 1, row, "统计指标", 1);
        appendTextCell(sb, 2, row, "数值", 1);
        sb.append("</row>");
        row++;

        row = appendMetricRow(sb, row, "记账笔数", String.valueOf(entries.size()), false, 2);
        row = appendMetricRow(sb, row, "本期总支出(元)", totalExpense.setScale(2, RoundingMode.HALF_UP).toPlainString(), true, 4);
        row = appendMetricRow(sb, row, "本期总收入(元)", totalIncome.setScale(2, RoundingMode.HALF_UP).toPlainString(), true, 5);
        row = appendMetricRow(sb, row, "本期结余(元)", balance.setScale(2, RoundingMode.HALF_UP).toPlainString(), true, 3);

        // 支出分类排行
        row++;
        sb.append("<row r=\"").append(row).append("\">");
        appendTextCell(sb, 1, row, "支出分类", 1);
        appendTextCell(sb, 2, row, "金额(元)", 1);
        appendTextCell(sb, 3, row, "笔数", 1);
        appendTextCell(sb, 4, row, "占比", 1);
        sb.append("</row>");
        row++;

        if (expenseCategories != null) {
            for (LedgerDtos.CategoryStat cat : expenseCategories) {
                sb.append("<row r=\"").append(row).append("\">");
                appendTextCell(sb, 1, row, safe(cat.categoryName()), 2);
                appendNumberCell(sb, 2, row, cat.amount(), 4);
                appendNumberCell(sb, 3, row, BigDecimal.valueOf(cat.count()), 2);
                appendTextCell(sb, 4, row, cat.percentage() + "%", 2);
                sb.append("</row>");
                row++;
            }
        }

        // 共享账本成员统计
        if (!personal && memberStats != null && !memberStats.isEmpty()) {
            row++;
            sb.append("<row r=\"").append(row).append("\">");
            appendTextCell(sb, 1, row, "成员", 1);
            appendTextCell(sb, 2, row, "支出(元)", 1);
            appendTextCell(sb, 3, row, "收入(元)", 1);
            appendTextCell(sb, 4, row, "支出占比", 1);
            sb.append("</row>");
            row++;
            for (LedgerDtos.MemberStat m : memberStats) {
                sb.append("<row r=\"").append(row).append("\">");
                appendTextCell(sb, 1, row, safe(m.displayName()), 2);
                appendNumberCell(sb, 2, row, m.expense(), 4);
                appendNumberCell(sb, 3, row, m.income(), 5);
                appendTextCell(sb, 4, row, m.expensePercentage() + "%", 2);
                sb.append("</row>");
                row++;
            }
        }

        sb.append("</sheetData>");
        sb.append("<mergeCells count=\"1\"><mergeCell ref=\"A1:D1\"/></mergeCells>");
        sb.append("</worksheet>");
        return sb.toString();
    }

    private static int appendMetricRow(StringBuilder sb, int row, String label, String val, boolean numeric, int style) {
        sb.append("<row r=\"").append(row).append("\">");
        appendTextCell(sb, 1, row, label, 2);
        if (numeric) {
            appendNumberCell(sb, 2, row, new BigDecimal(val), style);
        } else {
            appendTextCell(sb, 2, row, val, style);
        }
        sb.append("</row>");
        return row + 1;
    }

    private static void appendTextCell(StringBuilder sb, int col, int row, String text, int style) {
        sb.append("<c r=\"").append(colRef(col)).append(row).append("\" s=\"").append(style)
                .append("\" t=\"inlineStr\"><is><t>").append(escapeXml(text)).append("</t></is></c>");
    }

    private static void appendNumberCell(StringBuilder sb, int col, int row, BigDecimal num, int style) {
        BigDecimal safeNum = num == null ? BigDecimal.ZERO : num;
        sb.append("<c r=\"").append(colRef(col)).append(row).append("\" s=\"").append(style)
                .append("\"><v>").append(safeNum.toPlainString()).append("</v></c>");
    }

    private static String colRef(int colIndex) {
        StringBuilder sb = new StringBuilder();
        int n = colIndex;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private static String escapeXml(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '&') sb.append("&amp;");
            else if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else if (c == '"') sb.append("&quot;");
            else if (c == '\'') sb.append("&apos;");
            else if (c == '\t' || c == '\n' || c == '\r' || c >= 0x20) sb.append(c);
        }
        return sb.toString();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String sourceLabel(String sourceType) {
        if ("VOICE".equalsIgnoreCase(sourceType)) return "语音记账";
        if ("TEXT".equalsIgnoreCase(sourceType)) return "文字速记";
        return "手动记账";
    }

    private static String contentTypesXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>
                """;
    }

    private static String rootRelsXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
                """;
    }

    private static String workbookXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="账单明细" sheetId="1" r:id="rId1"/>
                    <sheet name="收支汇总" sheetId="2" r:id="rId2"/>
                  </sheets>
                </workbook>
                """;
    }

    private static String workbookRelsXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
                  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>
                """;
    }

    private static String stylesXml() {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <numFmts count="1">
                    <numFmt numFmtId="164" formatCode="0.00"/>
                  </numFmts>
                  <fonts count="5">
                    <font><sz val="11"/><color rgb="FF2C3E50"/><name val="Arial"/></font>
                    <font><b/><sz val="11"/><color rgb="FF334E68"/><name val="Arial"/></font>
                    <font><b/><sz val="12"/><color rgb="FF2C3E50"/><name val="Arial"/></font>
                    <font><sz val="11"/><color rgb="FFD64580"/><name val="Arial"/></font>
                    <font><sz val="11"/><color rgb="FF16A34A"/><name val="Arial"/></font>
                  </fonts>
                  <fills count="4">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="gray125"/></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFFFF0F6"/><bgColor indexed="64"/></patternFill></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFF4F7FB"/><bgColor indexed="64"/></patternFill></fill>
                  </fills>
                  <borders count="2">
                    <border><left/><right/><top/><bottom/><diagonal/></border>
                    <border>
                      <left style="thin"><color rgb="FFE2E8F0"/></left>
                      <right style="thin"><color rgb="FFE2E8F0"/></right>
                      <top style="thin"><color rgb="FFE2E8F0"/></top>
                      <bottom style="thin"><color rgb="FFE2E8F0"/></bottom>
                      <diagonal/>
                    </border>
                  </borders>
                  <cellStyleXfs count="1">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
                  </cellStyleXfs>
                  <cellXfs count="7">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
                    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
                    <xf numFmtId="164" fontId="3" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
                    <xf numFmtId="164" fontId="4" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
                    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
                  </cellXfs>
                </styleSheet>
                """;
    }
}
