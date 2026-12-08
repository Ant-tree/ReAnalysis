package com.anttree.reanalysis.reverse;

import com.anttree.reanalysis.common.JavaSourceScanner;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 디컴파일한 클래스 코드에서 메서드 하나의 선언과 본문을 잘라낸다.
 * jadx는 익명 클래스를 바깥 메서드 안에 펼쳐 보여주는데, 이때 메서드 코드 범위가 어긋날 수 있으므로
 * 선언 위치에서 짝이 맞는 닫는 중괄호까지를 직접 찾는다.
 */
final class MethodSource {

    private MethodSource() {
    }

    /**
     * @param code 디컴파일한 최상위 클래스 코드
     * @param declarationPosition 메서드가 선언된 위치(jadx의 정의 위치)
     */
    static Optional<String> extract(String code, int declarationPosition, String methodName) {
        if (code == null || declarationPosition <= 0 || declarationPosition >= code.length()) {
            return Optional.empty();
        }
        int lineStart = code.lastIndexOf('\n', declarationPosition) + 1;
        return bodyEnd(code, lineStart, methodName).map(end -> code.substring(lineStart, end + 1));
    }

    /**
     * jadx가 돌려준 메서드 코드가 해당 메서드 하나를 온전히 담고 있는지 확인한다.
     */
    static boolean isComplete(String methodCode, String methodName) {
        if (methodCode == null || methodCode.isBlank()) {
            return false;
        }
        return bodyEnd(methodCode, 0, methodName)
                .map(end -> methodCode.substring(end + 1).isBlank())
                .orElse(false);
    }

    private static Optional<Integer> bodyEnd(String code, int from, String methodName) {
        Matcher declaration = Pattern.compile("(?<![\\w$])" + Pattern.quote(methodName) + "\\s*\\(").matcher(code);
        if (!declaration.find(from)) {
            return Optional.empty();
        }
        JavaSourceScanner scanner = new JavaSourceScanner(code);
        if (!isDeclaration(scanner, code, from, declaration.start())) {
            return Optional.empty();
        }
        int parametersEnd = scanner.matching(declaration.end() - 1);
        if (parametersEnd < 0) {
            return Optional.empty();
        }
        int bodyStart = scanner.indexOf('{', parametersEnd);
        int statementEnd = scanner.indexOf(';', parametersEnd);
        if (bodyStart < 0 || (statementEnd >= 0 && statementEnd < bodyStart)) {
            return Optional.empty();
        }
        int bodyEnd = scanner.matching(bodyStart);
        return bodyEnd < 0 ? Optional.empty() : Optional.of(bodyEnd);
    }

    /**
     * 찾은 이름이 다른 문장 안의 호출이 아니라 선언인지 확인한다.
     * 선언 앞에는 어노테이션과 수식어만 오므로, 어노테이션 인자의 괄호 안을 빼면 중괄호나 세미콜론이 없어야 한다.
     */
    private static boolean isDeclaration(
            JavaSourceScanner scanner,
            String code,
            int from,
            int nameIndex
    ) {
        int index = from;
        while (index < nameIndex) {
            int next = scanner.indexOfAny("({};", index);
            if (next < 0 || next >= nameIndex) {
                return true;
            }
            if (code.charAt(next) != '(') {
                return false;
            }
            int close = scanner.matching(next);
            if (close < 0) {
                return false;
            }
            index = close + 1;
        }
        return true;
    }
}
