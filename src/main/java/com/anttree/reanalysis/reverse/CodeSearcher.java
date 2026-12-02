package com.anttree.reanalysis.reverse;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 클래스 이름, 멤버 이름, 디컴파일 코드에서 문자열을 찾는다.
 */
public final class CodeSearcher {

    private static final int MAX_HITS = 2000;
    private static final int SNIPPET_LIMIT = 160;

    private final Decompiler decompiler;

    public CodeSearcher(Decompiler decompiler) {
        this.decompiler = decompiler;
    }

    public void search(
            SearchQuery query,
            Consumer<SearchHit> sink,
            BooleanSupplier cancelled,
            ProgressSink progress
    ) {
        HitCounter counter = new HitCounter(sink);
        List<ClassEntry> classes = decompiler.catalog().all();
        searchNames(query, classes, counter, cancelled);
        if (query.includes(SearchQuery.Scope.CODE)) {
            searchCode(query, classes, counter, cancelled, progress);
        }
    }

    private void searchNames(
            SearchQuery query,
            List<ClassEntry> classes,
            HitCounter counter,
            BooleanSupplier cancelled
    ) {
        for (ClassEntry entry : classes) {
            if (cancelled.getAsBoolean() || counter.full()) {
                return;
            }
            if (query.includes(SearchQuery.Scope.CLASS_NAME) && query.matches(entry.rawName())) {
                counter.accept(new SearchHit(SearchQuery.Scope.CLASS_NAME, entry, entry.rawName(), -1));
            }
            if (query.includes(SearchQuery.Scope.MEMBER_NAME)) {
                searchMembers(query, entry, counter);
            }
        }
    }

    private void searchMembers(SearchQuery query, ClassEntry entry, HitCounter counter) {
        for (MemberEntry member : entry.members()) {
            if (query.matches(member.name())) {
                counter.accept(new SearchHit(
                        SearchQuery.Scope.MEMBER_NAME,
                        entry,
                        entry.rawName() + " :: " + member.displayText(),
                        -1
                ));
            }
        }
    }

    private void searchCode(
            SearchQuery query,
            List<ClassEntry> classes,
            HitCounter counter,
            BooleanSupplier cancelled,
            ProgressSink progress
    ) {
        Map<String, ClassEntry> topLevel = new LinkedHashMap<>();
        for (ClassEntry entry : classes) {
            if (!entry.isInner()) {
                topLevel.put(entry.internalName(), entry);
            }
        }
        int done = 0;
        for (ClassEntry entry : topLevel.values()) {
            if (cancelled.getAsBoolean() || counter.full()) {
                return;
            }
            searchInClassCode(query, entry, counter);
            progress.progress(++done, topLevel.size());
        }
    }

    private void searchInClassCode(SearchQuery query, ClassEntry entry, HitCounter counter) {
        String code;
        try {
            code = decompiler.decompile(entry).code();
        } catch (RuntimeException e) {
            AppLog.warn(Messages.get("codesearcher.decompile.failed", entry.rawName()));
            return;
        }
        int index = query.indexIn(code, 0);
        while (index >= 0 && !counter.full()) {
            counter.accept(new SearchHit(SearchQuery.Scope.CODE, entry, entry.rawName() + " : " + lineAt(code, index), index));
            index = query.indexIn(code, index + Math.max(1, query.length()));
        }
    }

    private static String lineAt(String code, int index) {
        int start = code.lastIndexOf('\n', index) + 1;
        int end = code.indexOf('\n', index);
        String line = code.substring(start, end < 0 ? code.length() : end).trim();
        return line.length() > SNIPPET_LIMIT ? line.substring(0, SNIPPET_LIMIT) + "..." : line;
    }

    private static final class HitCounter implements Consumer<SearchHit> {

        private final Consumer<SearchHit> sink;
        private int count;

        private HitCounter(Consumer<SearchHit> sink) {
            this.sink = sink;
        }

        @Override
        public void accept(SearchHit hit) {
            if (full()) {
                return;
            }
            count++;
            sink.accept(hit);
        }

        private boolean full() {
            return count >= MAX_HITS;
        }
    }
}
