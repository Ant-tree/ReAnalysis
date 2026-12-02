package com.anttree.reanalysis.project;

/**
 * 재패키징에 필요한 매니페스트 정보.
 */
public final class ManifestInfo {

    private final String packageName;
    private final int minSdkVersion;

    public ManifestInfo(String packageName, int minSdkVersion) {
        this.packageName = packageName;
        this.minSdkVersion = minSdkVersion;
    }

    public String packageName() {
        return packageName;
    }

    public int minSdkVersion() {
        return minSdkVersion;
    }

    /**
     * Android 5.0(API 21) 미만은 레거시 멀티덱스이므로 메인 dex에 들어갈 클래스를 지정해야 한다.
     */
    public boolean usesLegacyMultidex() {
        return minSdkVersion < 21;
    }
}
