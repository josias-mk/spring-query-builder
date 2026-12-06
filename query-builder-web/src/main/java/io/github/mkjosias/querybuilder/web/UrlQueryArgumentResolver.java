package io.github.mkjosias.querybuilder.web;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public final class UrlQueryArgumentResolver implements HandlerMethodArgumentResolver {

    private final UrlQueryDeclarations declarations;

    public UrlQueryArgumentResolver(UrlQueryDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return ParsedQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binderFactory) {
        Map<String, List<String>> parameters = new LinkedHashMap<>();
        request.getParameterMap().forEach((name, values) -> parameters.put(name, Arrays.asList(values)));
        return declarations.find(parameter).read(parameters);
    }
}
