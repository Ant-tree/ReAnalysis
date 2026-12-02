package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.patch.PatchApi;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 컴파일된 클래스에서 패치 어노테이션을 읽고 제거한다.
 */
final class PatchAnnotations {

    static final String PATCH = PatchApi.descriptorOf(PatchApi.PATCH);
    static final String REPLACE = PatchApi.descriptorOf(PatchApi.REPLACE);
    static final String ADD = PatchApi.descriptorOf(PatchApi.ADD);
    static final String SHADOW = PatchApi.descriptorOf(PatchApi.SHADOW);
    static final String TARGET_DEX = PatchApi.descriptorOf(PatchApi.TARGET_DEX);

    private PatchAnnotations() {
    }

    static Optional<String> stringValue(ClassNode node, String descriptor) {
        return find(node.invisibleAnnotations, descriptor)
                .or(() -> find(node.visibleAnnotations, descriptor))
                .flatMap(PatchAnnotations::valueOf);
    }

    static boolean has(MethodNode method, String descriptor) {
        return find(method.invisibleAnnotations, descriptor).isPresent()
                || find(method.visibleAnnotations, descriptor).isPresent();
    }

    static boolean has(FieldNode field, String descriptor) {
        return find(field.invisibleAnnotations, descriptor).isPresent()
                || find(field.visibleAnnotations, descriptor).isPresent();
    }

    static void strip(ClassNode node) {
        node.invisibleAnnotations = withoutApi(node.invisibleAnnotations);
        node.visibleAnnotations = withoutApi(node.visibleAnnotations);
    }

    static void strip(MethodNode method) {
        method.invisibleAnnotations = withoutApi(method.invisibleAnnotations);
        method.visibleAnnotations = withoutApi(method.visibleAnnotations);
    }

    static void strip(FieldNode field) {
        field.invisibleAnnotations = withoutApi(field.invisibleAnnotations);
        field.visibleAnnotations = withoutApi(field.visibleAnnotations);
    }

    private static Optional<AnnotationNode> find(List<AnnotationNode> annotations, String descriptor) {
        if (annotations == null) {
            return Optional.empty();
        }
        return annotations.stream().filter(annotation -> descriptor.equals(annotation.desc)).findFirst();
    }

    private static Optional<String> valueOf(AnnotationNode annotation) {
        List<Object> values = annotation.values == null ? List.of() : annotation.values;
        for (int i = 0; i + 1 < values.size(); i += 2) {
            if ("value".equals(values.get(i)) && values.get(i + 1) instanceof String) {
                return Optional.of((String) values.get(i + 1));
            }
        }
        return Optional.empty();
    }

    private static List<AnnotationNode> withoutApi(List<AnnotationNode> annotations) {
        if (annotations == null) {
            return null;
        }
        List<AnnotationNode> remaining = annotations.stream()
                .filter(annotation -> !annotation.desc.startsWith("L" + PatchApi.INTERNAL_PACKAGE))
                .collect(Collectors.toCollection(ArrayList::new));
        return remaining.isEmpty() ? null : remaining;
    }
}
