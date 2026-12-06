package io.github.mkjosias.querybuilder.openapi;

import io.github.mkjosias.querybuilder.Description;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.filter.FilterDescription;
import io.github.mkjosias.querybuilder.web.UrlQueryDeclarations;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import java.util.ArrayList;
import java.util.List;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.MethodParameter;
import org.springframework.web.method.HandlerMethod;

public final class UrlQueryOperationCustomizer implements OperationCustomizer {

    private static final List<String> QUANTIFIERS = List.of("some", "none", "every");

    private final UrlQueryDeclarations declarations;

    public UrlQueryOperationCustomizer(UrlQueryDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            if (ParsedQuery.class.equals(parameter.getParameterType())) {
                for (Parameter described : parametersOf(declarations.find(parameter).describe())) {
                    operation.addParametersItem(described);
                }
            }
        }
        return operation;
    }

    static List<Parameter> parametersOf(Description description) {
        List<Parameter> parameters = new ArrayList<>();
        for (FilterDescription filter : description.filters()) {
            if (filter.comparisons().isEmpty()) {
                parameters.add(single("filter[" + filter.name() + "]", "Filter " + filter.name() + "."));
            } else if (filter.quantified()) {
                for (String quantifier : QUANTIFIERS) {
                    parameters.add(single("filter[" + filter.name() + "][" + quantifier + "]",
                            "Filter " + filter.name() + ": " + quantifier + " of the rows must match. A comparison may follow: "
                                    + String.join(", ", filter.comparisons()) + "."));
                }
            } else {
                for (String comparison : filter.comparisons()) {
                    String name = "eq".equals(comparison)
                            ? "filter[" + filter.name() + "]"
                            : "filter[" + filter.name() + "][" + comparison + "]";
                    parameters.add(single(name, "Filter " + filter.name() + ", comparison " + comparison + "."));
                }
            }
        }
        if (!description.sorts().isEmpty()) {
            List<String> allowed = new ArrayList<>(description.sorts());
            description.sorts().forEach(name -> allowed.add("-" + name));
            String byDefault = description.defaultSort().isEmpty() ? "" : " Default: " + String.join(",", description.defaultSort()) + ".";
            parameters.add(list("sort", "Comma separated. A minus sign sorts in descending order." + byDefault, allowed));
        }
        if (!description.includes().isEmpty()) {
            parameters.add(list("include", "Comma separated: the relations to load and the computations to add.", description.includes()));
        }
        if (!description.fields().isEmpty()) {
            parameters.add(list("fields", "Comma separated: the columns to read.", description.fields()));
        }
        description.relationFields().forEach((relation, columns) ->
                parameters.add(list("fields[" + relation + "]", "Comma separated: the columns of " + relation + " to read.", columns)));
        return parameters;
    }

    private static Parameter single(String name, String description) {
        return new QueryParameter().name(name).description(description).required(false).schema(new StringSchema());
    }

    private static Parameter list(String name, String description, List<String> allowed) {
        StringSchema item = new StringSchema();
        allowed.forEach(item::addEnumItem);
        Schema<?> schema = new ArraySchema().items(item);
        return new QueryParameter().name(name).description(description).required(false).style(Parameter.StyleEnum.FORM).explode(false)
                .schema(schema);
    }
}
