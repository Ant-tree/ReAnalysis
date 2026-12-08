package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.common.JavaSourceScanner;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * jadx가 출력한 메서드 코드를 선언부와 본문으로 나눈다.
 * 메서드 앞의 주석과 어노테이션(@Override 등)은 패치 클래스에서 컴파일 오류를 낼 수 있으므로 제거한다.
 */
public final class DecompiledMethod {

    private static final List<String> REMOVED_MODIFIERS = List.of("abstract", "native", "default");

    private final String declaration;
    private final String body;

    private DecompiledMethod(String declaration, String body) {
        this.declaration = declaration;
        this.body = body;
    }

    /**
     * 메서드 하나를 온전히 담은 코드만 받아들인다. 중괄호 짝이 맞지 않거나 본문 뒤에 다른 코드가 붙어 있으면 비어 있다.
     */
    public static Optional<DecompiledMethod> parse(String code) {
        String text = stripLeadingDecorations(normalizeIndent(code).trim());
        JavaSourceScanner scanner = new JavaSourceScanner(text);
        int parametersStart = scanner.indexOf('(', 0);
        if (parametersStart < 0) {
            return Optional.empty();
        }
        int parametersEnd = scanner.matching(parametersStart);
        int bodyStart = parametersEnd < 0 ? -1 : scanner.indexOf('{', parametersEnd);
        int bodyEnd = bodyStart < 0 ? -1 : scanner.matching(bodyStart);
        if (bodyEnd < 0 || !text.substring(bodyEnd + 1).isBlank()) {
            return Optional.empty();
        }
        String declaration = removeModifiers(text.substring(0, bodyStart).trim());
        String body = text.substring(bodyStart + 1, bodyEnd);
        return Optional.of(new DecompiledMethod(declaration, trimBlankLines(body)));
    }

    public String declaration() {
        return declaration;
    }

    public String body() {
        return body;
    }

    private static String stripLeadingDecorations(String text) {
        String remaining = text;
        boolean changed = true;
        while (changed) {
            changed = false;
            String trimmed = remaining.trim();
            if (trimmed.startsWith("/*")) {
                int end = trimmed.indexOf("*/");
                remaining = end < 0 ? "" : trimmed.substring(end + 2);
                changed = true;
            } else if (trimmed.startsWith("//")) {
                int end = trimmed.indexOf('\n');
                remaining = end < 0 ? "" : trimmed.substring(end + 1);
                changed = true;
            } else if (trimmed.startsWith("@")) {
                remaining = skipAnnotation(trimmed);
                changed = true;
            }
        }
        return remaining.trim();
    }

    private static String skipAnnotation(String text) {
        int index = 1;
        while (index < text.length() && (Character.isJavaIdentifierPart(text.charAt(index)) || text.charAt(index) == '.')) {
            index++;
        }
        String rest = text.substring(index);
        if (rest.startsWith("(")) {
            int end = new JavaSourceScanner(rest).matching(0);
            return end < 0 ? "" : rest.substring(end + 1);
        }
        return rest;
    }

    private static String removeModifiers(String declaration) {
        String result = declaration;
        for (String modifier : REMOVED_MODIFIERS) {
            result = result.replaceAll("\\b" + modifier + "\\s+", "");
        }
        return result;
    }

    /**
     * 모든 줄에 공통으로 들어간 들여쓰기를 제거한다.
     */
    private static String normalizeIndent(String code) {
        List<String> lines = Arrays.asList(code.replace("\t", "    ").split("\n", -1));
        int indent = lines.stream()
                .filter(line -> !line.isBlank())
                .mapToInt(DecompiledMethod::leadingSpaces)
                .min()
                .orElse(0);
        return lines.stream()
                .map(line -> line.length() >= indent ? line.substring(indent) : line.trim())
                .collect(Collectors.joining("\n"));
    }

    private static int leadingSpaces(String line) {
        int count = 0;
        while (count < line.length() && line.charAt(count) == ' ') {
            count++;
        }
        return count;
    }

    private static String trimBlankLines(String body) {
        String result = body;
        while (result.startsWith("\n")) {
            result = result.substring(1);
        }
        while (result.endsWith("\n") || result.endsWith(" ")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
