package com.example.todolist.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.util.Set;
import java.util.Locale;

public class RelationalDatabaseCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String databaseType = context.getEnvironment()
                .getProperty("app.database.type", "mongodb")
                .toLowerCase(Locale.ROOT);
        return !"mongodb".equals(databaseType);
    }
}
