package com.valeerp.kernel.security;

import com.valeerp.kernel.company.CompanyContextFilter;
import com.valeerp.kernel.error.ProblemErrorController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WriteEndpointPermissionTest {

    private static final Set<RequestMethod> WRITES =
            EnumSet.of(RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE);

    @Test
    void everyWriteEndpointDeclaresPermission() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (BeanDefinition definition : scanner.findCandidateComponents("com.valeerp")) {
            Class<?> controller = Class.forName(definition.getBeanClassName());
            if (controller == ProblemErrorController.class || controller.getEnclosingClass() != null) {
                continue;
            }
            RequestMapping root = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            String prefix = root == null || root.path().length == 0 ? "" : root.path()[0];
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null || Arrays.stream(mapping.method()).noneMatch(WRITES::contains)) {
                    continue;
                }
                String path = prefix + (mapping.path().length == 0 ? "" : mapping.path()[0]);
                if (path.startsWith(CompanyContextFilter.INTEGRATION_PREFIX)) {
                    continue;
                }
                checked++;
                if (!method.isAnnotationPresent(RequiresPermission.class)) {
                    missing.add(controller.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertTrue(checked > 0);
        assertTrue(missing.isEmpty(), "Endpoints sin permiso: " + missing);
    }

    @Test
    void permissionCodesFollowTheAclFormat() {
        for (WritePermission permission : WritePermission.values()) {
            assertTrue(permission.code().matches("(catalog|inventory|purchase)\\.[a-z_]+\\.(create|read|write|unlink)"),
                    permission.code());
        }
    }
}
