package com.ivtms;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@SpringBootTest
public class ThymeleafParseTest {

    @Autowired
    private TemplateEngine templateEngine;

    @Test
    public void testParseDashboardRto() {
        try {
            Context context = new Context();
            // Just processing it without variables should throw parsing syntax errors
            templateEngine.process("dashboard-rto", context);
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }
}
