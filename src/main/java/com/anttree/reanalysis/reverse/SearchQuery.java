package com.anttree.reanalysis.reverse;

import com.anttree.reanalysis.common.Messages;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 전역 검색 조건.
 */
public final class SearchQuery {

    public enum Scope {
        CLASS_NAME("searchquery.scope.classname"),
        MEMBER_NAME("searchquery.scope.membername"),
        CODE("searchquery.scope.code");

        private final String labelKey;

        Scope(String labelKey) {
            this.labelKey = labelKey;
        }

        public String label() {
            return Messages.get(labelKey);
        }
    }

    private final String text;
    private final boolean caseSensitive;
    private final Set<Scope> scopes;

    public SearchQuery(String text, boolean caseSensitive, Set<Scope> scopes) {
        this.text = text;
        this.caseSensitive = caseSensitive;
        this.scopes = scopes.isEmpty() ? EnumSet.noneOf(Scope.class) : EnumSet.copyOf(scopes);
    }

    public boolean includes(Scope scope) {
        return scopes.contains(scope);
    }

    public boolean isBlank() {
        return text.isBlank() || scopes.isEmpty();
    }

    public boolean matches(String candidate) {
        return indexIn(candidate, 0) >= 0;
    }

    public int indexIn(String candidate, int from) {
        if (caseSensitive) {
            return candidate.indexOf(text, from);
        }
        return candidate.toLowerCase(Locale.ROOT).indexOf(text.toLowerCase(Locale.ROOT), from);
    }

    public int length() {
        return text.length();
    }
}
