package com.ivtms.test;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.FileTemplateResolver;

import java.io.StringWriter;

public class ThymeleafTest {
    public static void main(String[] args) {
        FileTemplateResolver resolver = new FileTemplateResolver();
        resolver.setPrefix("d:/Minor-2/ivtm/ivtm/backend/src/main/resources/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);

        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);

        Context context = new Context();
        context.setVariable("user", null);
        context.setVariable("applications", java.util.Collections.emptyList());
        context.setVariable("vehicles", java.util.Collections.emptyList());
        context.setVariable("permits", java.util.Collections.emptyList());
        context.setVariable("taxes", java.util.Collections.emptyList());
        context.setVariable("notifications", java.util.Collections.emptyList());

        try {
            System.out.println("Parsing dashboard-user...");
            StringWriter writer = new StringWriter();
            engine.process("dashboard-user", context, writer);
            System.out.println("Successfully parsed dashboard-user.html!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
