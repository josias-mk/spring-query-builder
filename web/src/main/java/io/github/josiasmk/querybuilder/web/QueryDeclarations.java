package io.github.josiasmk.querybuilder.web;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.BaseQuery;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.repository.core.support.RepositoryFactoryInformation;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

public final class QueryDeclarations implements ApplicationContextAware, SmartInitializingSingleton {

    private static final boolean JPA_PRESENT = ClassUtils.isPresent(
                    "io.github.josiasmk.querybuilder.jpa.Jpa", QueryDeclarations.class.getClassLoader())
            && ClassUtils.isPresent("jakarta.persistence.EntityManagerFactory", QueryDeclarations.class.getClassLoader());

    private ApplicationContext context;
    private Map<Key, QueryDeclaration<?, ?>> declarations = Map.of();

    @Override
    public void setApplicationContext(ApplicationContext context) throws BeansException {
        this.context = context;
    }

    @Override
    public void afterSingletonsInstantiated() {
        Map<Key, Found> found = new LinkedHashMap<>();
        for (String name : context.getBeanNamesForType(Object.class, false, false)) {
            Class<?> type = context.getType(name, false);
            if (type == null) {
                continue;
            }
            for (Class<?> candidate : Proxy.isProxyClass(type) ? type.getInterfaces() : new Class<?>[] {ClassUtils.getUserClass(type)}) {
                for (Method method : ReflectionUtils.getUniqueDeclaredMethods(candidate)) {
                    Declaration annotation = AnnotatedElementUtils.findMergedAnnotation(method, Declaration.class);
                    if (annotation != null) {
                        add(found, annotation.value(), candidate, method, name);
                    }
                }
            }
        }
        addRepositoryDefaults(found);
        Map<Key, QueryDeclaration<?, ?>> built = new HashMap<>();
        found.forEach((key, declaration) -> built.put(key, declaration.build(context)));
        declarations = Map.copyOf(built);
        checkEndpoints();
    }

    private void checkEndpoints() {
        for (RequestMappingHandlerMapping mapping : context.getBeansOfType(RequestMappingHandlerMapping.class, false, false).values()) {
            for (HandlerMethod endpoint : mapping.getHandlerMethods().values()) {
                for (MethodParameter parameter : endpoint.getMethodParameters()) {
                    if (BaseQuery.class.isAssignableFrom(parameter.getParameterType())) {
                        try {
                            Class<?> produced = find(parameter).paths().queryType();
                            if (!parameter.getParameterType().isAssignableFrom(produced)) {
                                throw new IllegalStateException("the declaration is written for " + produced.getName()
                                        + " but the parameter is a " + parameter.getParameterType().getName());
                            }
                        } catch (IllegalStateException e) {
                            throw new IllegalStateException(
                                    endpoint.getBeanType().getName() + "." + endpoint.getMethod().getName() + "(): " + e.getMessage(), e);
                        }
                    }
                }
            }
        }
    }

    public QueryDeclaration<?, ?> find(MethodParameter parameter) {
        Class<?> entity = ResolvableType.forMethodParameter(parameter).getGeneric(0).resolve();
        if (entity == null) {
            throw new IllegalStateException("the entity type of " + parameter + " cannot be resolved");
        }
        Declaration choice = parameter.getParameterAnnotation(Declaration.class);
        return find(entity, choice == null ? "" : choice.value());
    }

    QueryDeclaration<?, ?> find(Class<?> entity, String name) {
        QueryDeclaration<?, ?> declaration = declarations.get(new Key(entity, name));
        if (declaration == null) {
            throw new IllegalStateException("no declaration named '" + name + "' for " + entity.getName()
                    + ": add a method annotated @Declaration(\"" + name + "\") returning a QueryDeclaration<"
                    + entity.getSimpleName() + "> to any bean"
                    + (name.isEmpty() ? ", or a declaration() method to the repository of " + entity.getSimpleName() : ""));
        }
        return declaration;
    }

    private void add(Map<Key, Found> found, String name, Class<?> owner, Method method, String beanName) {
        String origin = owner.getName() + "." + method.getName() + "()";
        if (method.getParameterCount() != 0 || !QueryDeclaration.class.equals(method.getReturnType())) {
            throw new IllegalStateException("@Declaration " + origin + " must take no argument and return a QueryDeclaration");
        }
        Class<?> entity = ResolvableType.forMethodReturnType(method, owner).getGeneric(0).resolve();
        if (entity == null) {
            throw new IllegalStateException("the entity of " + origin + " cannot be resolved: return a QueryDeclaration of an entity");
        }
        ReflectionUtils.makeAccessible(method);
        register(found, new Key(entity, name), new Found(origin, () -> ReflectionUtils.invokeMethod(method, context.getBean(beanName))));
    }

    private void addRepositoryDefaults(Map<Key, Found> found) {
        Map<Class<?>, Map<String, Method>> byEntity = new LinkedHashMap<>();
        for (String factoryName : BeanFactoryUtils.beanNamesForTypeIncludingAncestors(context, RepositoryFactoryInformation.class, false, false)) {
            String name = BeanFactoryUtils.transformedBeanName(factoryName);
            RepositoryFactoryInformation<?, ?> information =
                    context.getBean(BeanFactory.FACTORY_BEAN_PREFIX + name, RepositoryFactoryInformation.class);
            Method method = ReflectionUtils.findMethod(information.getRepositoryInformation().getRepositoryInterface(), "declaration");
            if (method != null && method.getParameterCount() == 0 && QueryDeclaration.class.equals(method.getReturnType())
                    && !AnnotatedElementUtils.hasAnnotation(method, Declaration.class)) {
                Class<?> entity = ClassUtils.getUserClass(information.getRepositoryInformation().getDomainType());
                byEntity.computeIfAbsent(entity, ignored -> new LinkedHashMap<>()).put(name, method);
            }
        }
        byEntity.forEach((entity, methods) -> {
            List<String> names = new ArrayList<>(methods.keySet());
            String chosen = names.size() == 1 ? names.get(0) : primary(names);
            if (chosen == null) {
                throw new IllegalStateException("two repositories for " + entity.getName() + " have a declaration() method: " + names
                        + "; mark one repository @Primary");
            }
            Method method = methods.get(chosen);
            ReflectionUtils.makeAccessible(method);
            register(found, new Key(entity, ""), new Found(
                    chosen + ".declaration()", () -> ReflectionUtils.invokeMethod(method, context.getBean(chosen))));
        });
    }

    private String primary(List<String> names) {
        if (!(context.getAutowireCapableBeanFactory() instanceof ConfigurableListableBeanFactory factory)) {
            return null;
        }
        List<String> primaries = names.stream().filter(name -> factory.getMergedBeanDefinition(name).isPrimary()).toList();
        return primaries.size() == 1 ? primaries.get(0) : null;
    }

    private static void register(Map<Key, Found> found, Key key, Found declaration) {
        Found other = found.putIfAbsent(key, declaration);
        if (other != null) {
            throw new IllegalStateException("two declarations "
                    + (key.name().isEmpty() ? "without name" : "named '" + key.name() + "'")
                    + " for " + key.entity().getName() + ": " + other.origin() + " and " + declaration.origin());
        }
    }

    private record Key(Class<?> entity, String name) {}

    private record Found(String origin, Supplier<Object> declaration) {

        QueryDeclaration<?, ?> build(ApplicationContext context) {
            try {
                QueryDeclaration<?, ?> built = (QueryDeclaration<?, ?>) declaration.get();
                return JPA_PRESENT ? JpaValidation.validate(built, context) : built;
            } catch (RuntimeException e) {
                throw new IllegalStateException(origin + ": " + e.getMessage(), e);
            }
        }
    }
}
