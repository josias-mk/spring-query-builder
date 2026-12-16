package io.github.josiasmk.querybuilder.web;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.DeclarationValidator;
import io.github.josiasmk.querybuilder.BaseQuery;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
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

    private static final List<DeclarationValidator> VALIDATORS =
            ServiceLoader.load(DeclarationValidator.class, QueryDeclarations.class.getClassLoader()).stream()
                    .map(ServiceLoader.Provider::get).toList();

    private ApplicationContext context;
    private Map<Key, QueryDeclaration<?, ?>> declarations = Map.of();
    private Set<Key> namedByTheirSource = Set.of();
    private Set<Class<?>> repositoryTypes = Set.of();

    @Override
    public void setApplicationContext(ApplicationContext context) throws BeansException {
        this.context = context;
    }

    @Override
    public void afterSingletonsInstantiated() {
        List<Map.Entry<Key, Found>> found = new ArrayList<>();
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
        Map<Key, String> origins = new HashMap<>();
        Set<Key> implicit = new HashSet<>();
        found.forEach(entry -> {
            Key key = entry.getKey();
            Found declaration = entry.getValue();
            QueryDeclaration<?, ?> value = declaration.build(context);
            String name = key.name().isEmpty() ? value.paths().declarationName() : key.name();
            Key effective = new Key(key.entity(), name);
            String other = origins.putIfAbsent(effective, declaration.origin());
            if (other != null) {
                throw new IllegalStateException("two declarations "
                        + (name.isEmpty() ? "without name" : "named '" + name + "'")
                        + " for " + key.entity().getName() + ": " + other + " and " + declaration.origin());
            }
            if (key.name().isEmpty() && !name.isEmpty()) {
                implicit.add(effective);
            }
            built.put(effective, value);
        });
        declarations = Map.copyOf(built);
        namedByTheirSource = Set.copyOf(implicit);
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
            throw new IllegalStateException("the type read by " + parameter + " cannot be resolved");
        }
        Declaration choice = parameter.getParameterAnnotation(Declaration.class);
        return find(entity, choice == null ? "" : choice.value());
    }

    QueryDeclaration<?, ?> find(Class<?> entity, String name) {
        QueryDeclaration<?, ?> declaration = declarations.get(new Key(entity, name));
        if (declaration == null && name.isEmpty()) {
            List<Key> sameType = namedByTheirSource.stream().filter(key -> key.entity().equals(entity)).toList();
            if (sameType.size() == 1) {
                declaration = declarations.get(sameType.get(0));
            } else if (sameType.size() > 1) {
                throw new IllegalStateException("several declarations for " + entity.getName() + ": "
                        + sameType.stream().map(Key::name).sorted().toList()
                        + "; say which one this parameter reads with @Declaration(\"name\")");
            }
        }
        if (declaration == null) {
            throw new IllegalStateException("no declaration named '" + name + "' for " + entity.getName()
                    + ": add a method annotated @Declaration(\"" + name + "\") returning a QueryDeclaration<"
                    + entity.getSimpleName() + "> to any bean"
                    + (name.isEmpty() && repositoryTypes.contains(entity)
                            ? ", or a declaration() method to the repository of " + entity.getSimpleName() : ""));
        }
        return declaration;
    }

    private void add(List<Map.Entry<Key, Found>> found, String name, Class<?> owner, Method method, String beanName) {
        String origin = owner.getName() + "." + method.getName() + "()";
        if (method.getParameterCount() != 0 || !QueryDeclaration.class.equals(method.getReturnType())) {
            throw new IllegalStateException("@Declaration " + origin + " must take no argument and return a QueryDeclaration");
        }
        Class<?> entity = ResolvableType.forMethodReturnType(method, owner).getGeneric(0).resolve();
        if (entity == null) {
            throw new IllegalStateException("the type of " + origin + " cannot be resolved: return a QueryDeclaration<Type, Query<Type>>");
        }
        ReflectionUtils.makeAccessible(method);
        register(found, new Key(entity, name), new Found(origin, () -> ReflectionUtils.invokeMethod(method, context.getBean(beanName))));
    }

    private void addRepositoryDefaults(List<Map.Entry<Key, Found>> found) {
        Map<Class<?>, Map<String, Method>> byEntity = new LinkedHashMap<>();
        Set<Class<?>> domainTypes = new HashSet<>();
        for (String factoryName : BeanFactoryUtils.beanNamesForTypeIncludingAncestors(context, RepositoryFactoryInformation.class, false, false)) {
            String name = BeanFactoryUtils.transformedBeanName(factoryName);
            RepositoryFactoryInformation<?, ?> information =
                    context.getBean(BeanFactory.FACTORY_BEAN_PREFIX + name, RepositoryFactoryInformation.class);
            domainTypes.add(ClassUtils.getUserClass(information.getRepositoryInformation().getDomainType()));
            Method method = ReflectionUtils.findMethod(information.getRepositoryInformation().getRepositoryInterface(), "declaration");
            if (method != null && method.getParameterCount() == 0 && QueryDeclaration.class.equals(method.getReturnType())
                    && !AnnotatedElementUtils.hasAnnotation(method, Declaration.class)) {
                Class<?> entity = ClassUtils.getUserClass(information.getRepositoryInformation().getDomainType());
                byEntity.computeIfAbsent(entity, ignored -> new LinkedHashMap<>()).put(name, method);
            }
        }
        repositoryTypes = Set.copyOf(domainTypes);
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

    private static void register(List<Map.Entry<Key, Found>> found, Key key, Found declaration) {
        found.add(Map.entry(key, declaration));
    }

    private record Key(Class<?> entity, String name) {}

    private record Found(String origin, Supplier<Object> declaration) {

        QueryDeclaration<?, ?> build(ApplicationContext context) {
            try {
                QueryDeclaration<?, ?> built = (QueryDeclaration<?, ?>) declaration.get();
                QueryDeclaration<?, ?> validated = built;
                for (DeclarationValidator validator : VALIDATORS) {
                    validated = validator.validate(validated, context);
                }
                return validated;
            } catch (RuntimeException e) {
                throw new IllegalStateException(origin + ": " + e.getMessage(), e);
            }
        }
    }
}
