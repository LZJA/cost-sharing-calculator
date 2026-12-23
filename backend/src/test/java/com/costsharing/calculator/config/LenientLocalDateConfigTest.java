package com.costsharing.calculator.config;

import com.costsharing.calculator.ledger.LedgerDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lenientdate;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
class LenientLocalDateConfigTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void parsesIsoAndLegacyJsDateString() throws Exception {
        assertEquals(LocalDate.of(2026, 12, 23), LenientLocalDateConfig.parseLenient("2026-12-23"));
        assertEquals(
                LocalDate.of(2026, 12, 23),
                LenientLocalDateConfig.parseLenient("Wed Dec 23 2026 12:39:24 GMT+0800 (中国标准时间)-undefined-undefined")
        );
        assertEquals(
                LocalDate.of(2026, 1, 5),
                LenientLocalDateConfig.parseLenient("Mon Jan 05 2026 00:00:00 GMT+0800-undefined-undefined")
        );
        assertThrows(DateTimeParseException.class, () -> LenientLocalDateConfig.parseLenient("not-a-date"));

        String legacyJson = """
                {
                  "bookId": 2,
                  "templateIds": [10],
                  "entryDate": "Wed Dec 23 2026 12:39:24 GMT+0800 (中国标准时间)-undefined-undefined"
                }
                """;
        LedgerDtos.ApplyTemplatesRequest req = objectMapper.readValue(legacyJson, LedgerDtos.ApplyTemplatesRequest.class);
        assertEquals(LocalDate.of(2026, 12, 23), req.getEntryDate());
    }
}
