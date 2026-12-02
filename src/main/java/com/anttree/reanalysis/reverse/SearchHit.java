package com.anttree.reanalysis.reverse;

/**
 * 검색 결과 한 건.
 */
public final class SearchHit {

    private final SearchQuery.Scope scope;
    private final ClassEntry classEntry;
    private final String description;
    private final int position;

    public SearchHit(
            SearchQuery.Scope scope,
            ClassEntry classEntry,
            String description,
            int position
    ) {
        this.scope = scope;
        this.classEntry = classEntry;
        this.description = description;
        this.position = position;
    }

    public SearchQuery.Scope scope() {
        return scope;
    }

    public ClassEntry classEntry() {
        return classEntry;
    }

    public String description() {
        return description;
    }

    /**
     * 디컴파일 코드 안의 위치. 알 수 없으면 -1이다.
     */
    public int position() {
        return position;
    }
}
