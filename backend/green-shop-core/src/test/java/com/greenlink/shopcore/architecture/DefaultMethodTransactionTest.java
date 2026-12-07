package com.greenlink.shopcore.architecture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 유스케이스 인터페이스의 default 메서드가 같은 이름의 쓰기 트랜잭션 메서드를 부르는 구조면,
 * 같은 객체 안 호출이라 @Transactional 이 적용되지 않는다(#1053 운영 신규 발주 장애).
 * 이런 default 메서드는 서비스에서 @Transactional 로 직접 구현해야 한다.
 */
class DefaultMethodTransactionTest {

    private static final String BASE_PACKAGE = "com.greenlink.shopcore";

    @Test
    void 쓰기_트랜잭션_메서드의_default_오버로드는_서비스에서_트랜잭션과_함께_직접_구현한다() throws Exception {
        assertThat(violations(BASE_PACKAGE)).isEmpty();
    }

    static List<String> violations(String basePackage) throws ReflectiveOperationException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Service.class));
        List<String> violations = new ArrayList<>();
        for (BeanDefinition bd : scanner.findCandidateComponents(basePackage)) {
            Class<?> service = Class.forName(bd.getBeanClassName());
            for (Class<?> iface : allInterfaces(service)) {
                for (Method def : iface.getDeclaredMethods()) {
                    if (!def.isDefault()) continue;
                    Method resolved = service.getMethod(def.getName(), def.getParameterTypes());
                    boolean overridden = resolved.getDeclaringClass() == service;
                    if (overridden && isWriteTransactional(resolved)) continue;
                    if (hasWriteTransactionalOverload(service, def)) {
                        violations.add(service.getSimpleName() + " 가 " + iface.getSimpleName() + "." + def.getName()
                            + Arrays.toString(def.getParameterTypes())
                            + " default 메서드를 @Transactional 로 직접 구현하지 않음");
                    }
                }
            }
        }
        return violations;
    }

    private static List<Class<?>> allInterfaces(Class<?> type) {
        List<Class<?>> result = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            collect(c.getInterfaces(), result);
        }
        return result;
    }

    private static void collect(Class<?>[] ifaces, List<Class<?>> result) {
        for (Class<?> i : ifaces) {
            if (!result.contains(i)) {
                result.add(i);
                collect(i.getInterfaces(), result);
            }
        }
    }

    private static boolean hasWriteTransactionalOverload(Class<?> service, Method def) {
        for (Method m : service.getDeclaredMethods()) {
            if (m.getName().equals(def.getName()) && !Arrays.equals(m.getParameterTypes(), def.getParameterTypes())
                && Modifier.isPublic(m.getModifiers()) && isWriteTransactional(m)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWriteTransactional(Method m) {
        Transactional tx = m.getAnnotation(Transactional.class);
        return tx != null && !tx.readOnly();
    }
}
