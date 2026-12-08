package com.anttree.reanalysis.common;

/**
 * Java 소스에서 문자열, 문자 리터럴, 주석을 건너뛰며 괄호와 문자를 찾는다.
 */
public final class JavaSourceScanner {

    private final String text;

    public JavaSourceScanner(String text) {
        this.text = text;
    }

    /**
     * 여는 괄호('(' 또는 '{')에 짝이 맞는 닫는 괄호의 위치. 찾지 못하면 -1이다.
     */
    public int matching(int openIndex) {
        if (openIndex < 0 || openIndex >= text.length()) {
            return -1;
        }
        char open = text.charAt(openIndex);
        char close = open == '(' ? ')' : '}';
        int depth = 0;
        int index = openIndex;
        while (index < text.length()) {
            int skipped = skipLiteralOrComment(index);
            if (skipped != index) {
                index = skipped;
                continue;
            }
            char current = text.charAt(index);
            if (current == open) {
                depth++;
            } else if (current == close && --depth == 0) {
                return index;
            }
            index++;
        }
        return -1;
    }

    /**
     * 리터럴과 주석 밖에 있는 문자의 첫 위치. 찾지 못하면 -1이다.
     */
    public int indexOf(char target, int from) {
        return indexOfAny(String.valueOf(target), from);
    }

    /**
     * 리터럴과 주석 밖에 있는, targets 중 하나인 문자의 첫 위치. 찾지 못하면 -1이다.
     */
    public int indexOfAny(String targets, int from) {
        int index = Math.max(0, from);
        while (index < text.length()) {
            int skipped = skipLiteralOrComment(index);
            if (skipped != index) {
                index = skipped;
                continue;
            }
            if (targets.indexOf(text.charAt(index)) >= 0) {
                return index;
            }
            index++;
        }
        return -1;
    }

    /**
     * 리터럴과 주석 밖의 중괄호가 모두 짝이 맞는지 확인한다.
     */
    public boolean isBraceBalanced() {
        int depth = 0;
        int index = 0;
        while (index < text.length()) {
            int skipped = skipLiteralOrComment(index);
            if (skipped != index) {
                index = skipped;
                continue;
            }
            char current = text.charAt(index);
            if (current == '{') {
                depth++;
            } else if (current == '}' && --depth < 0) {
                return false;
            }
            index++;
        }
        return depth == 0;
    }

    /**
     * index에서 리터럴이나 주석이 시작하면 그 다음 위치를, 아니면 index를 그대로 돌려준다.
     */
    private int skipLiteralOrComment(int index) {
        if (text.startsWith("//", index)) {
            int lineEnd = text.indexOf('\n', index);
            return lineEnd < 0 ? text.length() : lineEnd;
        }
        if (text.startsWith("/*", index)) {
            int commentEnd = text.indexOf("*/", index + 2);
            return commentEnd < 0 ? text.length() : commentEnd + 2;
        }
        char current = text.charAt(index);
        if (current == '"' || current == '\'') {
            return skipQuoted(index, current);
        }
        return index;
    }

    private int skipQuoted(int index, char quote) {
        int cursor = index + 1;
        while (cursor < text.length()) {
            char current = text.charAt(cursor);
            if (current == '\\') {
                cursor += 2;
                continue;
            }
            if (current == quote || current == '\n') {
                return cursor + 1;
            }
            cursor++;
        }
        return text.length();
    }
}
