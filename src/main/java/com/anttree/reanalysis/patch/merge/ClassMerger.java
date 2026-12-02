package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InnerClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 이름이 대상 클래스로 바뀐 패치 클래스 하나를 대상 클래스에 병합한다.
 */
final class ClassMerger {

    private final ClassNode target;
    private final ClassNode patch;
    private final String patchLabel;
    private final List<FieldNode> constantAssignments = new ArrayList<>();

    ClassMerger(ClassNode target, ClassNode patch, String patchLabel) {
        this.target = target;
        this.patch = patch;
        this.patchLabel = patchLabel;
    }

    void merge(Set<String> helperClassNames) {
        target.version = Math.max(target.version & 0xFFFF, patch.version & 0xFFFF);
        for (FieldNode field : patch.fields) {
            mergeField(field);
        }
        MethodNode classInit = null;
        for (MethodNode method : patch.methods) {
            if ("<clinit>".equals(method.name)) {
                classInit = method;
                continue;
            }
            mergeMethod(method);
        }
        InitializerInjector injector = new InitializerInjector(target);
        if (injector.injectInstanceInitializer(patch)) {
            AppLog.info(Messages.get("classmerger.init.instance", patchLabel));
        }
        if (injector.injectStaticInitializer(classInit, constantAssignments)) {
            AppLog.info(Messages.get("classmerger.init.static", patchLabel));
        }
        mergeInnerClassEntries(helperClassNames);
        new CallSiteFixer(target).fix();
    }

    private void mergeField(FieldNode field) {
        if (PatchAnnotations.has(field, PatchAnnotations.SHADOW)) {
            verifyShadowField(field);
            return;
        }
        if (PatchAnnotations.has(field, PatchAnnotations.REPLACE)) {
            replaceField(field);
            return;
        }
        addField(field);
    }

    private void verifyShadowField(FieldNode field) {
        if (!Members.hasFieldNamed(target, field.name)) {
            AppLog.warn(Messages.get("classmerger.shadow.field.missing", patchLabel, field.name));
        }
    }

    private void replaceField(FieldNode field) {
        FieldNode original = Members.field(target, field.name)
                .orElseThrow(() -> new MergeException(Messages.get("classmerger.replace.field.missing", patchLabel, field.name)));
        if (!original.desc.equals(field.desc)) {
            throw new MergeException(Messages.get("classmerger.field.type.mismatch", patchLabel, field.name, original.desc, field.desc));
        }
        if (Members.isStatic(original.access) != Members.isStatic(field.access)) {
            throw new MergeException(Messages.get("classmerger.field.static.mismatch", patchLabel, field.name));
        }
        // 대상 클래스의 초기화 이후에 새 값을 대입하므로 final을 해제한다.
        original.access &= ~Opcodes.ACC_FINAL;
        if (Members.isStatic(field.access) && field.value != null) {
            original.value = field.value;
            constantAssignments.add(field);
        }
        AppLog.info(Messages.get("classmerger.field.replaced", patchLabel, field.name));
    }

    private void addField(FieldNode field) {
        if (Members.hasFieldNamed(target, field.name)) {
            throw new MergeException(Messages.get("classmerger.field.exists", patchLabel, field.name));
        }
        PatchAnnotations.strip(field);
        target.fields.add(field);
        if (!Members.isSynthetic(field.access)) {
            AppLog.info(Messages.get("classmerger.field.added", patchLabel, field.name));
        }
    }

    private void mergeMethod(MethodNode method) {
        if ("<init>".equals(method.name) || Members.isBridge(method.access)) {
            return;
        }
        boolean replace = PatchAnnotations.has(method, PatchAnnotations.REPLACE);
        boolean add = PatchAnnotations.has(method, PatchAnnotations.ADD);
        boolean shadow = PatchAnnotations.has(method, PatchAnnotations.SHADOW);
        if (shadow || (!replace && !add && Members.hasNoBody(method.access))) {
            verifyShadowMethod(method);
            return;
        }
        if (replace) {
            replaceMethod(method);
            return;
        }
        addMethod(method);
    }

    private void verifyShadowMethod(MethodNode method) {
        if (Members.method(target, method.name, method.desc).isEmpty()) {
            AppLog.warn(Messages.get("classmerger.shadow.method.missing", patchLabel, method.name + method.desc));
        }
    }

    private void replaceMethod(MethodNode method) {
        MethodNode original = Members.method(target, method.name, method.desc)
                .orElseThrow(() -> new MergeException(Messages.get(
                        "classmerger.replace.method.missing",
                        patchLabel,
                        method.name + method.desc,
                        Members.overloadsOf(target, method.name)
                )));
        if (Members.isStatic(original.access) != Members.isStatic(method.access)) {
            throw new MergeException(Messages.get("classmerger.method.static.mismatch", patchLabel, method.name));
        }
        if (Members.hasNoBody(method.access)) {
            throw new MergeException(Messages.get("classmerger.replace.method.nobody", patchLabel, method.name));
        }
        original.instructions = method.instructions;
        original.tryCatchBlocks = method.tryCatchBlocks;
        original.localVariables = method.localVariables;
        original.visibleLocalVariableAnnotations = method.visibleLocalVariableAnnotations;
        original.invisibleLocalVariableAnnotations = method.invisibleLocalVariableAnnotations;
        original.maxStack = method.maxStack;
        original.maxLocals = method.maxLocals;
        original.access &= ~(Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
        AppLog.info(Messages.get("classmerger.method.replaced", patchLabel, method.name + method.desc));
    }

    private void addMethod(MethodNode method) {
        if (Members.hasNoBody(method.access)) {
            throw new MergeException(Messages.get("classmerger.add.method.nobody", patchLabel, method.name));
        }
        if (Members.method(target, method.name, method.desc).isPresent()) {
            throw new MergeException(Messages.get("classmerger.method.exists", patchLabel, method.name + method.desc));
        }
        PatchAnnotations.strip(method);
        target.methods.add(method);
        if (!Members.isSynthetic(method.access)) {
            AppLog.info(Messages.get("classmerger.method.added", patchLabel, method.name + method.desc));
        }
    }

    /**
     * 패치에서 생긴 익명/내부 클래스의 InnerClasses 항목을 대상 클래스에도 등록한다.
     */
    private void mergeInnerClassEntries(Set<String> helperClassNames) {
        for (InnerClassNode inner : patch.innerClasses) {
            boolean helper = helperClassNames.contains(inner.name);
            boolean registered = target.innerClasses.stream().anyMatch(existing -> existing.name.equals(inner.name));
            if (helper && !registered) {
                target.innerClasses.add(inner);
            }
        }
    }
}
