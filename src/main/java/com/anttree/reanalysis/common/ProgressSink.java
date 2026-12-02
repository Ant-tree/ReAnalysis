package com.anttree.reanalysis.common;

/**
 * 오래 걸리는 작업의 진행 상황을 전달받는 대상.
 */
public interface ProgressSink {

    ProgressSink NONE = new ProgressSink() {
        @Override
        public void step(String message) {
        }

        @Override
        public void progress(int done, int total) {
        }
    };

    void step(String message);

    void progress(int done, int total);
}
