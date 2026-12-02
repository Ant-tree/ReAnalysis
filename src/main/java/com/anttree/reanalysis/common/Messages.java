package com.anttree.reanalysis.common;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * 화면, 로그, 오류 메시지의 다국어 문자열. 메시지 파일은 resources/i18n 아래의 UTF-8 properties이다.
 * <ul>
 *   <li>ui_{언어}.properties: 화면(ui 패키지) 문자열</li>
 *   <li>core_{언어}.properties: 그 밖의 로그, 오류, 생성 코드 주석</li>
 * </ul>
 * 인자가 있는 메시지는 MessageFormat 형식({0}, {1})이며, 작은따옴표는 두 번('') 써야 한다.
 */
public final class Messages {

    public static final Locale KOREAN = Locale.KOREAN;
    public static final Locale ENGLISH = Locale.ENGLISH;

    private static final List<String> BUNDLES = List.of("i18n/ui", "i18n/core");
    private static final ResourceBundle.Control NO_FALLBACK = ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private static volatile Locale locale = defaultLocale();

    private Messages() {
    }

    /**
     * 사용할 언어를 정한다. 애플리케이션 시작 시 화면을 만들기 전에 호출한다.
     */
    public static void use(Locale requested) {
        locale = KOREAN.getLanguage().equals(requested.getLanguage()) ? KOREAN : ENGLISH;
        Locale.setDefault(locale);
    }

    public static Locale locale() {
        return locale;
    }

    public static boolean isKorean() {
        return KOREAN.equals(locale);
    }

    public static String get(String key, Object... arguments) {
        String pattern = lookup(key);
        if (arguments.length == 0) {
            return pattern;
        }
        return new MessageFormat(pattern, locale).format(arguments);
    }

    private static String lookup(String key) {
        for (String bundle : BUNDLES) {
            try {
                return ResourceBundle.getBundle(bundle, locale, NO_FALLBACK).getString(key);
            } catch (MissingResourceException ignored) {
                // 다음 메시지 파일에서 찾는다.
            }
        }
        return "!" + key + "!";
    }

    private static Locale defaultLocale() {
        return KOREAN.getLanguage().equals(Locale.getDefault().getLanguage()) ? KOREAN : ENGLISH;
    }
}
