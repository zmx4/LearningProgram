package com.tick.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

@TestConfiguration(proxyBeanMethods = false)
public class ContractDatabase {
    @Bean
    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).setScriptEncoding("UTF-8")
                .addScript("classpath:notifications/schema.sql")
                .addScript("classpath:notifications/recipients.sql")
                .addScript("classpath:incentive/check-in.sql")
                .addScript("classpath:assessment/schema.sql")
                .addScript("classpath:course/schema.sql")
                .addScript("classpath:resource/schema.sql")
                .addScript("classpath:group/schema.sql")
                .addScript("classpath:discussion/schema.sql").build();
    }
}
