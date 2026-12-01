package io.github.mkjosias.querybuilder.web;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import jakarta.persistence.EntityManagerFactory;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.ApplicationContext;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.repository.support.Repositories;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public final class UrlQueryArgumentResolver implements HandlerMethodArgumentResolver {

    private final ApplicationContext context;
    private final Map<Key, JpaUrlQuery<?>> declarations = new ConcurrentHashMap<>();

    public UrlQueryArgumentResolver(ApplicationContext context) {
        this.context = context;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return JpaParsedQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binderFactory) {
        Class<?> entity = ResolvableType.forMethodParameter(parameter).getGeneric(0).resolve();
        if (entity == null) {
            throw new IllegalStateException("the entity type of " + parameter + " cannot be resolved");
        }
        UrlQuery choice = parameter.getParameterAnnotation(UrlQuery.class);
        Key key = new Key(ClassUtils.getUserClass(parameter.getContainingClass()), entity, choice == null ? "" : choice.value());
        JpaUrlQuery<?> declaration = declarations.computeIfAbsent(key, this::declareAndValidate);

        Map<String, List<String>> parameters = new LinkedHashMap<>();
        request.getParameterMap().forEach((name, values) -> parameters.put(name, Arrays.asList(values)));
        return declaration.read(parameters);
    }

    private JpaUrlQuery<?> declareAndValidate(Key key) {
        JpaUrlQuery<?> declaration = declare(key);
        EntityManagerFactory factory = context.getBeanProvider(EntityManagerFactory.class).getIfUnique();
        return factory == null ? declaration : declaration.validate(factory.getMetamodel());
    }

    private JpaUrlQuery<?> declare(Key key) {
        for (Method method : ReflectionUtils.getUniqueDeclaredMethods(key.controller())) {
            UrlQueryDeclaration declaration = AnnotatedElementUtils.findMergedAnnotation(method, UrlQueryDeclaration.class);
            if (declaration != null && declaration.value().equals(key.name()) && declares(method, key.entity())) {
                return build(key, method);
            }
        }
        JpaUrlQuery<?> fromRepository = fromRepository(key);
        if (fromRepository != null) {
            return fromRepository;
        }
        if (!key.name().isEmpty() && context.containsBean(key.name())) {
            return context.getBean(key.name(), JpaUrlQuery.class);
        }
        if (key.name().isEmpty()) {
            Object unique = context
                    .getBeanProvider(ResolvableType.forClassWithGenerics(JpaUrlQuery.class, key.entity()))
                    .getIfUnique();
            if (unique != null) {
                return (JpaUrlQuery<?>) unique;
            }
        }
        throw new IllegalStateException("no declaration named '" + key.name() + "' for " + key.entity().getName()
                + ": add a @UrlQueryDeclaration method to " + key.controller().getName()
                + ", a method " + (key.name().isEmpty() ? "urlQuery" : key.name()) + "() returning a JpaUrlQuery to the repository of "
                + key.entity().getSimpleName() + ", or a JpaUrlQuery bean");
    }

    private JpaUrlQuery<?> fromRepository(Key key) {
        Repositories repositories = new Repositories(context);
        Optional<Object> repository = repositories.getRepositoryFor(key.entity());
        if (repository.isEmpty()) {
            return null;
        }
        Class<?> repositoryInterface =
                repositories.getRepositoryInformationFor(key.entity()).orElseThrow().getRepositoryInterface();
        Method method = ReflectionUtils.findMethod(repositoryInterface, key.name().isEmpty() ? "urlQuery" : key.name());
        if (method == null || method.getParameterCount() != 0 || !JpaUrlQuery.class.equals(method.getReturnType())) {
            return null;
        }
        ReflectionUtils.makeAccessible(method);
        return (JpaUrlQuery<?>) ReflectionUtils.invokeMethod(method, repository.get());
    }

    private static boolean declares(Method method, Class<?> entity) {
        if (method.getParameterCount() != 1 || !JpaUrlQuery.Builder.class.equals(method.getParameterTypes()[0])) {
            return false;
        }
        return entity.equals(ResolvableType.forMethodParameter(method, 0).getGeneric(0).resolve());
    }

    @SuppressWarnings("unchecked")
    private JpaUrlQuery<?> build(Key key, Method method) {
        JpaUrlQuery.Builder<Object> builder = JpaUrlQuery.of((Class<Object>) key.entity());
        ReflectionUtils.makeAccessible(method);
        ReflectionUtils.invokeMethod(method, context.getBean(key.controller()), builder);
        return builder.build();
    }

    private record Key(Class<?> controller, Class<?> entity, String name) {}
}
