package io.github.josiasmk.querybuilder.web;

import io.github.josiasmk.querybuilder.BaseQuery;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public final class QueryArgumentResolver implements HandlerMethodArgumentResolver {

    private final QueryDeclarations declarations;

    public QueryArgumentResolver(QueryDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return BaseQuery.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binderFactory) {
        Map<String, List<String>> parameters = new LinkedHashMap<>();
        request.getParameterMap().forEach((name, values) -> parameters.put(name, Arrays.asList(values)));
        BaseQuery<?> query = declarations.find(parameter).read(parameters);
        if (!parameter.getParameterType().isInstance(query)) {
            throw new IllegalStateException(parameter.getParameterType().getSimpleName() + " cannot receive a "
                    + query.getClass().getSimpleName() + ": the declaration of this parameter was written with another tool");
        }
        return query;
    }
}
