package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;

@Converter
public class CsvConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> values) {
        return values == null ? null : String.join(",", values);
    }

    @Override
    public List<String> convertToEntityAttribute(String text) {
        return text == null ? null : text.isEmpty() ? List.of() : Arrays.asList(text.split(","));
    }
}
