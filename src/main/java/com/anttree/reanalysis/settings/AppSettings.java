package com.anttree.reanalysis.settings;

import java.util.Locale;

/**
 * 사용자 설정. JSON으로 직렬화되므로 필드 이름을 바꾸면 기존 설정과 호환되지 않는다.
 */
public final class AppSettings {

    public enum Theme {
        LIGHT, DARK
    }

    /**
     * 화면 언어. SYSTEM이면 운영체제 언어가 한국어일 때 한국어, 그 밖에는 영어를 쓴다.
     */
    public enum Language {
        SYSTEM, KOREAN, ENGLISH;

        public Locale locale() {
            switch (this) {
                case KOREAN:
                    return Locale.KOREAN;
                case ENGLISH:
                    return Locale.ENGLISH;
                default:
                    return Locale.getDefault();
            }
        }
    }

    private String androidSdkPath;
    private String workspaceRoot;
    private String lastOpenDirectory;
    private String selectedSigningProfileId;
    private boolean fullDexRoundTrip;
    private boolean preferEclipseCompiler;
    private Theme theme = Theme.DARK;
    private Language language = Language.SYSTEM;

    public String androidSdkPath() {
        return androidSdkPath;
    }

    public void changeAndroidSdkPath(String androidSdkPath) {
        this.androidSdkPath = androidSdkPath;
    }

    public String workspaceRoot() {
        return workspaceRoot;
    }

    public void changeWorkspaceRoot(String workspaceRoot) {
        this.workspaceRoot = workspaceRoot;
    }

    public String lastOpenDirectory() {
        return lastOpenDirectory;
    }

    public void changeLastOpenDirectory(String lastOpenDirectory) {
        this.lastOpenDirectory = lastOpenDirectory;
    }

    public String selectedSigningProfileId() {
        return selectedSigningProfileId;
    }

    public void selectSigningProfile(String profileId) {
        this.selectedSigningProfileId = profileId;
    }

    /**
     * true이면 패치 대상 dex 전체를 jar로 변환한 뒤 다시 dex로 만든다.
     * false이면 패치된 클래스만 jar에서 dex로 변환하고 나머지 클래스는 원본 dex 형태로 보존한다.
     */
    public boolean fullDexRoundTrip() {
        return fullDexRoundTrip;
    }

    public void changeFullDexRoundTrip(boolean fullDexRoundTrip) {
        this.fullDexRoundTrip = fullDexRoundTrip;
    }

    public boolean preferEclipseCompiler() {
        return preferEclipseCompiler;
    }

    public void changePreferEclipseCompiler(boolean preferEclipseCompiler) {
        this.preferEclipseCompiler = preferEclipseCompiler;
    }

    public Theme theme() {
        return theme == null ? Theme.DARK : theme;
    }

    public void changeTheme(Theme theme) {
        this.theme = theme;
    }

    public Language language() {
        return language == null ? Language.SYSTEM : language;
    }

    public void changeLanguage(Language language) {
        this.language = language;
    }
}
