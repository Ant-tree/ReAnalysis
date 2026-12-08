package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.convert.ClassPathReader;
import com.anttree.reanalysis.convert.DefaultPackage;
import com.anttree.reanalysis.reverse.ClassCatalog;
import com.anttree.reanalysis.reverse.ClassEntry;
import com.anttree.reanalysis.reverse.Decompiler;
import com.anttree.reanalysis.reverse.MemberEntry;
import jadx.core.codegen.TypeGen;
import jadx.core.dex.info.AccessInfo;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.nodes.ClassNode;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 대상 클래스를 분석해 패치 소스 템플릿을 만든다.
 * 대상 클래스의 필드와 메서드는 @Shadow 선언으로 넣어 패치 코드에서 바로 참조할 수 있게 한다.
 */
public final class PatchTemplateGenerator {

    private static final String INDENT = "    ";
    private static final String OBJECT = "java/lang/Object";
    private static final Pattern NESTED_THROWABLE = Pattern.compile("\\)\\s*throws\\s+(?:java\\.lang\\.)?Throwable\\s*\\{");
    private static final Pattern CLASS_DECLARATION = Pattern.compile("\\bclass\\s+([\\w$]+)");
    private static final Set<String> API_NAMES = Set.of(
            PatchApi.PATCH, PatchApi.REPLACE, PatchApi.ADD, PatchApi.SHADOW, PatchApi.TARGET_DEX
    );

    private final Decompiler decompiler;
    private final ClassCatalog catalog;
    private final ClassPathReader platformClasses;
    private final JavaTypeNames typeNames;

    public PatchTemplateGenerator(Decompiler decompiler, ClassPathReader platformClasses) {
        this.decompiler = decompiler;
        this.catalog = decompiler.catalog();
        this.platformClasses = platformClasses;
        this.typeNames = new JavaTypeNames(classExists());
    }

    public static String patchClassNameFor(ClassEntry target, Predicate<String> taken) {
        String prefix = sourcePackageOf(target) + ".";
        String base = prefix + identifierOf(target.simpleName()) + "_Patch";
        String candidate = base;
        for (int suffix = 2; taken.test(candidate); suffix++) {
            candidate = base + suffix;
        }
        return candidate;
    }

    /**
     * 클래스 이름을 Java 식별자로 쓸 수 있게 바꾼다. ($, -처럼 쓸 수 없거나 헷갈리는 문자는 _로 바꾼다)
     */
    private static String identifierOf(String name) {
        StringBuilder identifier = new StringBuilder();
        for (char current : name.toCharArray()) {
            identifier.append(Character.isJavaIdentifierPart(current) && current != '$' ? current : '_');
        }
        if (identifier.length() == 0 || !Character.isJavaIdentifierStart(identifier.charAt(0))) {
            identifier.insert(0, '_');
        }
        return identifier.toString();
    }

    public PatchTemplate createPatch(String patchClassName, ClassEntry target, List<MemberEntry> replacements) {
        if (target.isInterface()) {
            throw new ReAnalysisException(Messages.get("patchtemplategenerator.interface.unsupported", target.rawName()));
        }
        String simpleName = patchClassName.substring(patchClassName.lastIndexOf('.') + 1);
        boolean extendsTarget = canExtend(target);
        StringBuilder source = new StringBuilder();
        source.append("package ").append(sourcePackageOf(target)).append(";\n\n");
        appendImports(source, target);
        appendHeader(source, target, extendsTarget);
        source.append("@Patch(\"").append(target.rawName()).append("\")\n");
        source.append("public abstract class ").append(simpleName)
                .append(extendsTarget ? " extends " + typeNames.nameInPackage(target.internalName()) : classHierarchy(target))
                .append(" {\n\n");
        if (extendsTarget) {
            appendConstructor(source, simpleName, target.internalName(), target, true);
        } else {
            appendConstructor(source, simpleName, internalNameOf(target.javaClass().getClassNode().getSuperClass()), target, false);
            appendShadows(source, target, replacements);
        }
        source.append(INDENT).append("// ---- ").append(Messages.get("patchtemplategenerator.section.patch")).append(" ----\n");
        for (MemberEntry replacement : replacements) {
            source.append('\n').append(replacementSnippet(replacement, simpleName));
        }
        source.append("}\n");
        return new PatchTemplate(patchClassName, source.toString());
    }

    /**
     * 패치 클래스가 대상 클래스를 상속할 수 있는지 확인한다.
     * 익명 클래스, 바깥 인스턴스가 필요한 내부 클래스, enum은 상속할 수 없으므로 @Shadow 방식을 사용한다.
     */
    public boolean canExtend(ClassEntry target) {
        AccessInfo access = target.javaClass().getClassNode().getAccessFlags();
        if (target.isInterface() || access.isEnum() || access.isAnnotation()) {
            return false;
        }
        if (target.isInner() && !access.isStatic()) {
            return false;
        }
        return typeNames.isReferable(Type.getObjectType(target.internalName()));
    }

    /**
     * 기존 멤버를 교체하는 @Replace 선언. 메서드는 디컴파일 결과를 본문으로 채운다.
     *
     * @param patchSimpleName 패치 클래스의 단순 이름. 디컴파일 코드의 "대상.this"를 바꾸는 데 쓴다.
     */
    public String replacementSnippet(MemberEntry member, String patchSimpleName) {
        if (member.isConstructor()) {
            throw new ReAnalysisException(Messages.get("patchtemplategenerator.constructor.unsupported"));
        }
        if (!JavaTypeNames.isIdentifier(member.name())) {
            throw new ReAnalysisException(Messages.get("patchtemplategenerator.identifier.invalid", member.name()));
        }
        if (!member.isMethod()) {
            return fieldReplacement(member);
        }
        boolean extendsTarget = canExtend(member.owner());
        String qualifiedThis = "\\b" + Pattern.quote(member.owner().javaClass().getName()) + "\\.this\\b";
        return decompiler.methodCode(member)
                .flatMap(DecompiledMethod::parse)
                .map(method -> methodReplacement(
                        extendsTarget ? withoutPrivate(method.declaration()) : method.declaration(),
                        withoutNestedThrowable(method.body())
                                .replaceAll(qualifiedThis, Matcher.quoteReplacement(patchSimpleName + ".this"))
                ))
                .orElseGet(() -> methodReplacement(
                        extendsTarget ? withoutPrivate(signatureOf(member)) : signatureOf(member),
                        INDENT + "throw new UnsupportedOperationException(\"TODO\");"
                ));
    }

    /**
     * 컴파일할 때 대상 클래스의 private 메서드는 package 접근으로 열리므로, 교체 메서드도 private을 빼야 재정의 오류가 나지 않는다.
     * 병합 결과에는 대상 메서드의 원래 접근 제어가 유지된다.
     */
    private static String withoutPrivate(String declaration) {
        return declaration.replaceFirst("\\bprivate\\s+", "");
    }

    /**
     * 패치 소스에 들어 있는 @Shadow 선언 한 줄. 같은 멤버를 교체할 때 이 줄을 지운다.
     */
    public Optional<String> shadowLine(MemberEntry member) {
        if (member.isConstructor() || member.isSynthetic() || !isDeclarable(member)) {
            return Optional.empty();
        }
        if (!member.isMethod()) {
            return Optional.of(INDENT + "@Shadow " + modifiers(member) + typeNames.sourceName(Type.getType(member.descriptor()))
                    + " " + member.name() + ";");
        }
        Type methodType = Type.getMethodType(member.descriptor());
        return Optional.of(INDENT + "@Shadow " + modifiers(member) + "native "
                + typeNames.sourceName(methodType.getReturnType()) + " " + member.name()
                + "(" + parameters(methodType) + ");");
    }

    public String standaloneClass(String className, String dexName) {
        int dot = className.lastIndexOf('.');
        String packageName = dot < 0 ? "" : className.substring(0, dot);
        String simpleName = className.substring(dot + 1);
        StringBuilder source = new StringBuilder();
        if (!packageName.isEmpty()) {
            source.append("package ").append(packageName).append(";\n\n");
        }
        source.append("import ").append(PatchApi.PACKAGE).append(".TargetDex;\n\n")
                .append("/**\n")
                .append(" * ").append(Messages.get("patchtemplategenerator.standalone.description")).append("\n")
                .append(" * ").append(Messages.get("patchtemplategenerator.standalone.replace")).append("\n")
                .append(" */\n")
                .append("@TargetDex(\"").append(dexName).append("\")\n")
                .append("public class ").append(simpleName).append(" {\n\n")
                .append("}\n");
        return source.toString();
    }

    /**
     * 기존 패치 소스의 마지막 닫는 괄호 앞에 멤버 선언을 넣고, 같은 멤버의 @Shadow 선언은 지운다.
     */
    public String insertReplacement(String patchText, MemberEntry member) {
        Matcher className = CLASS_DECLARATION.matcher(patchText);
        String patchSimpleName = className.find() ? className.group(1) : member.owner().simpleName() + "_Patch";
        String snippet = replacementSnippet(member, patchSimpleName);
        String text = shadowLine(member)
                .map(line -> removeLine(patchText, line))
                .orElse(patchText);
        int closing = text.lastIndexOf('}');
        if (closing < 0) {
            return text + "\n" + snippet;
        }
        return text.substring(0, closing) + "\n" + snippet + text.substring(closing);
    }

    /**
     * 패치 소스의 패키지. 기본 패키지 클래스는 jadx 표기와 같이 defpackage에 둔다.
     */
    private static String sourcePackageOf(ClassEntry target) {
        return target.packageName().isEmpty() ? DefaultPackage.NAME : target.packageName();
    }

    private void appendImports(StringBuilder source, ClassEntry target) {
        source.append("import ").append(PatchApi.PACKAGE).append(".Patch;\n");
        source.append("import ").append(PatchApi.PACKAGE).append(".Replace;\n");
        source.append("import ").append(PatchApi.PACKAGE).append(".Add;\n");
        source.append("import ").append(PatchApi.PACKAGE).append(".Shadow;\n");
        for (String line : decompiledImports(target)) {
            source.append(line).append('\n');
        }
        source.append('\n');
    }

    private List<String> decompiledImports(ClassEntry target) {
        String code;
        try {
            code = decompiler.decompile(target).code();
        } catch (RuntimeException e) {
            return List.of();
        }
        return Arrays.stream(code.split("\n"))
                .map(String::trim)
                .filter(line -> line.startsWith("import ") && line.endsWith(";"))
                .filter(line -> !API_NAMES.contains(importedSimpleName(line)))
                .collect(Collectors.toList());
    }

    private static String importedSimpleName(String importLine) {
        String imported = importLine.substring(0, importLine.length() - 1);
        return imported.substring(imported.lastIndexOf('.') + 1);
    }

    private void appendHeader(StringBuilder source, ClassEntry target, boolean extendsTarget) {
        String targetType = typeNames.nameInPackage(target.internalName());
        source.append("/**\n")
                .append(" * ").append(Messages.get("patchtemplategenerator.header.target", target.rawName(), target.dexName())).append("\n")
                .append(" *\n")
                .append(" * @Replace : ").append(Messages.get("patchtemplategenerator.header.replace")).append("\n")
                .append(" * @Add     : ").append(Messages.get("patchtemplategenerator.header.add")).append("\n")
                .append(" * @Shadow  : ").append(Messages.get("patchtemplategenerator.header.shadow")).append("\n")
                .append(" * ").append(Messages.get("patchtemplategenerator.header.constructor")).append("\n")
                .append(" * ").append(Messages.get("patchtemplategenerator.header.initializer")).append("\n");
        if (extendsTarget) {
            source.append(" * ").append(Messages.get("patchtemplategenerator.header.extends.members")).append("\n")
                    .append(" * ").append(Messages.get("patchtemplategenerator.header.extends.this", targetType)).append("\n")
                    .append(" * ").append(Messages.get("patchtemplategenerator.header.extends.super")).append("\n");
        } else {
            source.append(" * ").append(Messages.get("patchtemplategenerator.header.shadow.this", targetType)).append("\n");
        }
        source.append(" */\n");
    }

    private String classHierarchy(ClassEntry target) {
        ClassNode node = target.javaClass().getClassNode();
        StringBuilder hierarchy = new StringBuilder();
        String superName = internalNameOf(node.getSuperClass());
        if (superName != null && !OBJECT.equals(superName) && typeNames.isReferable(Type.getObjectType(superName))) {
            hierarchy.append(" extends ").append(typeNames.sourceName(superName));
        }
        List<String> interfaces = node.getInterfaces().stream()
                .map(PatchTemplateGenerator::internalNameOf)
                .filter(name -> name != null && typeNames.isReferable(Type.getObjectType(name)))
                .map(typeNames::sourceName)
                .collect(Collectors.toList());
        if (!interfaces.isEmpty()) {
            hierarchy.append(" implements ").append(String.join(", ", interfaces));
        }
        return hierarchy.toString();
    }

    /**
     * 상위 클래스(상속 방식이면 대상 클래스) 생성자를 호출하는 컴파일용 생성자.
     *
     * @param widened 대상 클래스처럼 컴파일용 사본에서 접근 제어가 풀린 클래스인지 여부
     */
    private void appendConstructor(
            StringBuilder source,
            String simpleName,
            String superName,
            ClassEntry target,
            boolean widened
    ) {
        if (superName == null || OBJECT.equals(superName)) {
            return;
        }
        boolean samePackage = packageOf(superName).equals(target.packageName());
        // 컴파일용 사본은 생성자가 없는 대상 클래스에 인자 없는 생성자를 넣어 두므로 super()를 호출한다.
        Optional<String> arguments = superConstructorArguments(superName, samePackage, widened)
                .or(() -> widened ? Optional.of("") : Optional.empty());
        source.append(INDENT).append("// ").append(Messages.get("patchtemplategenerator.constructor.comment")).append("\n");
        if (arguments.isEmpty()) {
            source.append(INDENT).append("// TODO: ").append(Messages.get("patchtemplategenerator.constructor.todo")).append("\n\n");
            return;
        }
        source.append(INDENT).append(simpleName).append("() {\n")
                .append(INDENT).append(INDENT).append("super(").append(arguments.get()).append(");\n")
                .append(INDENT).append("}\n\n");
    }

    private Optional<String> superConstructorArguments(String superName, boolean samePackage, boolean widened) {
        return constructorDescriptors(superName, samePackage || widened, widened).stream()
                .map(Type::getMethodType)
                .filter(type -> Arrays.stream(type.getArgumentTypes()).allMatch(typeNames::isReferable))
                .min(Comparator.comparingInt(type -> type.getArgumentTypes().length))
                .map(type -> Arrays.stream(type.getArgumentTypes())
                        .map(this::defaultValueOf)
                        .collect(Collectors.joining(", ")));
    }

    private List<String> constructorDescriptors(String superName, boolean samePackage, boolean widened) {
        Optional<ClassEntry> appClass = catalog.find(superName);
        if (appClass.isPresent()) {
            return appClass.get().members().stream()
                    .filter(member -> "<init>".equals(member.name()))
                    .filter(member -> widened || isConstructorAccessible(member.access(), samePackage))
                    .map(MemberEntry::descriptor)
                    .collect(Collectors.toList());
        }
        return platformClasses.read(superName)
                .map(bytes -> {
                    org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
                    new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE);
                    return node.methods.stream()
                            .filter(method -> "<init>".equals(method.name))
                            .filter(method -> isConstructorAccessible(method.access, samePackage))
                            .map(method -> method.desc)
                            .collect(Collectors.toList());
                })
                .orElse(List.of());
    }

    /**
     * JVM 내부 이름의 패키지(점 구분). 기본 패키지는 빈 문자열이다.
     */
    private static String packageOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash).replace('/', '.');
    }

    private static boolean isConstructorAccessible(int access, boolean samePackage) {
        if ((access & Opcodes.ACC_PRIVATE) != 0) {
            return false;
        }
        boolean packagePrivate = (access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0;
        return !packagePrivate || samePackage;
    }

    private String defaultValueOf(Type type) {
        switch (type.getSort()) {
            case Type.BOOLEAN:
                return "false";
            case Type.CHAR:
                return "'\\0'";
            case Type.BYTE:
                return "(byte) 0";
            case Type.SHORT:
                return "(short) 0";
            case Type.INT:
                return "0";
            case Type.LONG:
                return "0L";
            case Type.FLOAT:
                return "0f";
            case Type.DOUBLE:
                return "0d";
            default:
                return "(" + typeNames.sourceName(type) + ") null";
        }
    }

    private void appendShadows(StringBuilder source, ClassEntry target, List<MemberEntry> replacements) {
        List<String> replacedIds = replacements.stream().map(MemberEntry::shortId).collect(Collectors.toList());
        List<String> lines = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (MemberEntry member : target.members()) {
            if (replacedIds.contains(member.shortId()) || member.isConstructor() || member.isSynthetic()) {
                continue;
            }
            Optional<String> line = shadowLine(member);
            if (line.isPresent()) {
                lines.add(line.get());
            } else {
                skipped.add(member.name());
            }
        }
        if (lines.isEmpty() && skipped.isEmpty()) {
            return;
        }
        source.append(INDENT).append("// ---- ").append(Messages.get("patchtemplategenerator.section.shadows")).append(" ----\n");
        for (String line : lines) {
            source.append(line).append('\n');
        }
        if (!skipped.isEmpty()) {
            source.append(INDENT).append("// ").append(Messages.get("patchtemplategenerator.shadows.skipped", String.join(", ", skipped))).append('\n');
        }
        source.append('\n');
    }

    private String fieldReplacement(MemberEntry member) {
        Type type = Type.getType(member.descriptor());
        return INDENT + "@Replace\n"
                + INDENT + modifiers(member) + typeNames.sourceName(type) + " " + member.name()
                + " = " + defaultValueOf(type) + "; // " + Messages.get("patchtemplategenerator.field.newvalue") + "\n";
    }

    /**
     * 본문 안의 익명 클래스, 지역 클래스 메서드에서 jadx가 붙인 "throws Throwable"을 지운다.
     * 이 메서드들은 인터페이스나 상위 클래스 메서드를 재정의하므로 더 넓은 예외를 선언하면 컴파일되지 않고,
     * 재정의 메서드는 예외 선언을 줄여도 된다.
     */
    static String withoutNestedThrowable(String body) {
        return NESTED_THROWABLE.matcher(body).replaceAll(") {");
    }

    private static String methodReplacement(String declaration, String body) {
        String indentedBody = Arrays.stream(body.split("\n", -1))
                .map(line -> line.isBlank() ? "" : INDENT + line)
                .collect(Collectors.joining("\n"));
        return INDENT + "@Replace\n"
                + INDENT + declaration + " {\n"
                + indentedBody + "\n"
                + INDENT + "}\n";
    }

    private String signatureOf(MemberEntry member) {
        Type methodType = Type.getMethodType(member.descriptor());
        return modifiers(member) + typeNames.sourceName(methodType.getReturnType()) + " " + member.name()
                + "(" + parameters(methodType) + ")";
    }

    private String parameters(Type methodType) {
        Type[] arguments = methodType.getArgumentTypes();
        List<String> parameters = new ArrayList<>();
        for (int i = 0; i < arguments.length; i++) {
            parameters.add(typeNames.sourceName(arguments[i]) + " p" + i);
        }
        return String.join(", ", parameters);
    }

    private boolean isDeclarable(MemberEntry member) {
        if (!JavaTypeNames.isIdentifier(member.name())) {
            return false;
        }
        if (!member.isMethod()) {
            return typeNames.isReferable(Type.getType(member.descriptor()));
        }
        Type methodType = Type.getMethodType(member.descriptor());
        return typeNames.isReferable(methodType.getReturnType())
                && Arrays.stream(methodType.getArgumentTypes()).allMatch(typeNames::isReferable);
    }

    private static String modifiers(MemberEntry member) {
        int access = member.access();
        StringBuilder modifiers = new StringBuilder();
        if ((access & Opcodes.ACC_PUBLIC) != 0) {
            modifiers.append("public ");
        } else if ((access & Opcodes.ACC_PROTECTED) != 0) {
            modifiers.append("protected ");
        } else if ((access & Opcodes.ACC_PRIVATE) != 0) {
            modifiers.append("private ");
        }
        if ((access & Opcodes.ACC_STATIC) != 0) {
            modifiers.append("static ");
        }
        return modifiers.toString();
    }

    private static String removeLine(String text, String line) {
        String target = line.trim();
        return Arrays.stream(text.split("\n", -1))
                .filter(candidate -> !candidate.trim().equals(target))
                .collect(Collectors.joining("\n"));
    }

    private static String internalNameOf(ArgType type) {
        if (type == null || !type.isObject()) {
            return null;
        }
        String signature = TypeGen.signature(type);
        if (!signature.startsWith("L") || !signature.endsWith(";")) {
            return null;
        }
        String withoutGenerics = signature.contains("<") ? signature.substring(0, signature.indexOf('<')) + ";" : signature;
        return withoutGenerics.substring(1, withoutGenerics.length() - 1);
    }

    private Predicate<String> classExists() {
        return internalName -> catalog.contains(internalName) || platformClasses.read(internalName).isPresent();
    }
}
