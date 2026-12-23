package com.costsharing.calculator.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 兼容解析前端旧版小程序误传的 JS Date.toString() 字符串
 * （如 "Wed Dec 23 2026 12:39:24 GMT+0800 (中国标准时间)-undefined-undefined"），
 * 确保已发布旧版客户端在未升级前也能正常使用首页快捷记账与模板一键入账。
 */
@Configuration
public class LenientLocalDateConfig {

    private static final Pattern JS_DATE_PREFIX = Pattern.compile(
            "^(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun)\\s+([A-Za-z]{3})\\s+(\\d{1,2})\\s+(\\d{4})\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final DateTimeFormatter JS_MONTH_DAY_YEAR =
            DateTimeFormatter.ofPattern("MMM d yyyy", Locale.ENGLISH);

    public static LocalDate parseLenient(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException isoEx) {
            Matcher matcher = JS_DATE_PREFIX.matcher(trimmed);
            if (matcher.find()) {
                String mon = matcher.group(1);
                String normalizedMon = mon.substring(0, 1).toUpperCase(Locale.ENGLISH)
                        + mon.substring(1).toLowerCase(Locale.ENGLISH);
                String normalized = normalizedMon + " " + matcher.group(2) + " " + matcher.group(3);
                return LocalDate.parse(normalized, JS_MONTH_DAY_YEAR);
            }
            throw isoEx;
        }
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer lenientLocalDateCustomizer() {
        return builder -> builder.deserializerByType(LocalDate.class, new JsonDeserializer<>() {
            @Override
            public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                if (text == null || text.trim().isEmpty()) {
                    return null;
                }
                try {
                    return parseLenient(text);
                } catch (DateTimeParseException ex) {
                    throw InvalidFormatException.from(p, "日期格式不正确: " + text, text, LocalDate.class);
                }
            }
        });
    }
}
