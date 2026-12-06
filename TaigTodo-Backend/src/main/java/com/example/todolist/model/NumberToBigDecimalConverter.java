package com.example.todolist.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.math.BigDecimal;

@Converter
public class NumberToBigDecimalConverter implements AttributeConverter<Number, BigDecimal> {
    @Override
    public BigDecimal convertToDatabaseColumn(Number value) {
        return value == null ? null : new BigDecimal(value.toString());
    }

    @Override
    public Number convertToEntityAttribute(BigDecimal value) {
        return value;
    }
}
