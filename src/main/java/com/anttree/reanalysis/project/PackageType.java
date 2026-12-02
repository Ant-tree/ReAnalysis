package com.anttree.reanalysis.project;

/**
 * 입력 패키지 형식. dex 파일이 위치하는 zip 내부 경로가 다르다.
 */
public enum PackageType {

    APK(""),
    AAB("base/dex/");

    private final String dexDirectory;

    PackageType(String dexDirectory) {
        this.dexDirectory = dexDirectory;
    }

    public String dexDirectory() {
        return dexDirectory;
    }

    public String extension() {
        return name().toLowerCase();
    }
}
