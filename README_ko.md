# ReAnalysis

[English](README.md) | **한국어**

APK/AAB를 분석(리버싱)하고, Java로 작성한 코드로 앱의 메서드와 필드를 바꾼 뒤 다시 패키징, 서명, 설치까지 하는 데스크톱 도구입니다.

- **분석**: jadx로 dex 단위 클래스 목록, 디컴파일 코드, Smali를 보여주고 검색과 선언 이동을 지원합니다.
- **패치**: 바꿀 코드를 Java로 작성하면 컴파일한 뒤 원본 클래스에 병합합니다.
- **재패키징**: dex를 jar로 변환하고, jar에서 코드를 병합한 뒤, D8로 jar를 다시 dex로 만들어 패키지 파일을 갱신합니다.
- **서명/설치**: 서명 정보를 관리하고 결과물을 재서명하며, ADB로 APK를 설치하거나 AAB를 bundletool로 디바이스에 설치합니다.

![재패키징 흐름](pics/pipeline_ko.svg)

## 요구 사항

| 항목 | 내용 |
|------|------|
| 빌드 | JDK 17 (Gradle 툴체인으로 지정, 바이트코드와 API는 Java 11 기준) |
| 실행 | Java 11 이상. JDK에서 실행하면 javac를, JRE에서 실행하면 내장 ECJ를 사용합니다. |
| Android SDK | 선택. adb(설치), aapt2(AAB 설치), zipalign, 최신 android.jar를 찾는 데 사용합니다. 없으면 내장 android.jar와 zipalign-java를 사용하며 설치 기능은 쓸 수 없습니다. |

## 빌드와 실행

모든 의존성을 포함한 fat jar를 만듭니다.

```bash
./gradlew jar
```

결과물은 `build/libs/ReAnalysis-1.0.0.jar`입니다.

```bash
java -jar build/libs/ReAnalysis-1.0.0.jar
```

APK/AAB 경로를 인자로 주면 시작하면서 엽니다. 개발 중에는 Gradle로 바로 실행할 수 있습니다.

```bash
./gradlew run
```

Gradle 래퍼는 `gradle/wrapper/gradle-wrapper.properties`의 `distributionUrl`에서 Gradle 8.2를 내려받습니다. 환경에 맞게 바꿔 쓰세요.

## 사용 방법

1. **열기**: 툴바의 [열기] 또는 창에 파일을 끌어다 놓습니다. 왼쪽 트리에 dex별 클래스 목록이 나타납니다.
2. **분석**: 클래스를 두 번 누르면 디컴파일 코드가 열립니다.
   - Ctrl(맥은 Cmd)+클릭 또는 F3: 선언으로 이동
   - Ctrl+F: 현재 탭에서 찾기, Ctrl+Shift+F: 클래스 이름, 멤버 이름, 디컴파일 코드 전체 검색
   - 클래스 우클릭: Smali 보기, 패치 만들기
3. **패치 만들기**: 트리에서 메서드/필드를 우클릭해 교체 패치를 고르거나, 코드 안에서 우클릭해 커서 위치의 메서드를 교체합니다. 같은 클래스의 패치가 이미 있으면 그 소스에 추가합니다.
4. **코드 작성**: 패치 소스를 Java로 고치고 Ctrl+S로 저장합니다. [컴파일 검사]로 오류를 확인하면 오류가 난 줄이 강조됩니다.
5. **빌드**: 툴바에서 서명 정보를 고른 뒤 [빌드]를 누릅니다. 결과물은 작업 공간의 `output` 폴더에 생깁니다.
6. **설치**: [설치]를 누르고 디바이스를 고릅니다. 서명이 다른 같은 앱이 설치되어 있으면 [기존 앱을 제거한 뒤 설치]를 선택합니다(앱 데이터가 지워집니다).

왼쪽 아래 패치 목록의 체크 상자로 빌드에 포함할 패치를 고를 수 있습니다.

## 가이드: 메서드 패치하기

`MainActivity.onCreate`에 로그를 남기도록 바꾸는 예시입니다.

### 1. 클래스를 열고 교체 패치 만들기

APK를 연 뒤 왼쪽 위 필터에 클래스 이름을 입력하고 클래스를 펼칩니다. 메서드를 우클릭해 **이 메서드 교체 패치**를 고릅니다. 디컴파일 코드 안에서 우클릭해 **커서 위치의 메서드 교체 패치**를 골라도 됩니다.

![클래스를 열고 메서드 우클릭](pics/guide/ko-1-open.png)

### 2. 생성된 템플릿 확인

새 탭에 패치 소스가 열립니다. 패치 클래스는 대상 클래스를 상속하고, `@Replace` 메서드는 디컴파일 본문으로 채워집니다. 왼쪽 아래 패치 목록에도 추가됩니다.

![생성된 패치 템플릿](pics/guide/ko-2-template.png)

### 3. 코드 수정과 컴파일 검사

본문을 Java로 고치고 Ctrl+S로 저장합니다. 툴바의 **컴파일 검사**를 누르면 오류가 난 줄이 빨간색으로 강조되고 로그에 오류가 나타납니다.

![컴파일 오류 강조](pics/guide/ko-3-error.png)

### 4. 오류를 고치고 빌드

오류를 고친 뒤 툴바에서 서명 정보를 고르고 **빌드**를 누릅니다. 로그에 병합, dex 재생성, 패키지 갱신, 서명 과정이 나타나고, 서명된 APK가 작업 공간의 `output` 폴더에 만들어집니다. **설치**를 누르면 연결된 디바이스에 설치합니다.

![빌드 완료](pics/guide/ko-4-build.png)

## 언어

화면, 로그, 오류 메시지, 새로 만드는 패치 템플릿의 주석을 한국어와 영어로 지원합니다. [설정]의 언어에서 시스템 기본, 한국어, English 중 하나를 고르며, 프로그램을 다시 시작하면 적용됩니다. 시스템 기본은 운영체제 언어가 한국어이면 한국어, 그 밖에는 영어입니다.

메시지는 `src/main/resources/i18n`의 UTF-8 properties 파일에 있습니다. `ui_*`는 화면 문자열, `core_*`는 그 밖의 로그와 오류 메시지이며, 두 언어 파일의 키는 같아야 합니다.

## 패치 작성법

메서드를 교체하면 다음과 같은 템플릿이 만들어지고, 본문은 디컴파일 코드로 채워집니다.

```java
package com.example.app;

import android.os.Bundle;
import com.anttree.reanalysis.patch.api.Add;
import com.anttree.reanalysis.patch.api.Patch;
import com.anttree.reanalysis.patch.api.Replace;

@Patch("com.example.app.MainActivity")
public abstract class MainActivity_Patch extends MainActivity {

    // 컴파일을 위한 생성자 (병합되지 않음)
    MainActivity_Patch() {
        super();
    }

    @Replace
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);          // MainActivity의 상위 클래스 메서드 호출
        android.util.Log.d("Patch", "onCreate: " + secretToken);  // private 필드도 바로 참조
        showBanner();
    }

    @Add
    private void showBanner() {
        new Thread(() -> android.util.Log.d("Patch", "banner")).start();
    }

    @Add
    private int retryCount = 3;          // 대상 클래스 생성자의 끝에서 대입
}
```

| 어노테이션 | 의미 |
|------------|------|
| `@Patch("대상 클래스")` | 패치 클래스에 붙입니다. 내부 클래스는 `Outer$Inner`, 기본 패키지 클래스는 `j3` 또는 `defpackage.j3`로 씁니다. |
| `@Replace` | 이름과 시그니처가 같은 메서드의 본문, 또는 필드의 값을 교체합니다. |
| `@Add` | 새 메서드나 필드를 추가합니다. |
| `@Shadow` | 대상 클래스의 멤버를 참조하기 위한 선언입니다. 병합되지 않습니다. |
| `@TargetDex("classes2.dex")` | [새 클래스]로 만든 클래스를 넣을 dex를 지정합니다. |

알아 둘 점은 다음과 같습니다.

- 패치 클래스는 대상 클래스를 상속합니다. 컴파일할 때만 대상 클래스의 private/final을 풀어 두므로, private 멤버를 그대로 쓰고 `this`를 대상 타입으로 넘길 수 있습니다. 병합된 결과에는 원래 접근 제어가 유지됩니다.
- `super.method()`는 대상 클래스의 상위 클래스 메서드를 호출합니다.
- jadx가 표시하는 이름을 그대로 쓸 수 있습니다. 기본 패키지 클래스(`defpackage.j3`), Java 식별자가 아닌 멤버의 별칭(Kotlin의 `getLambda-3`이 `m6024getLambda3`로 표시되는 경우), Kotlin `$default` 같은 synthetic 메서드를 컴파일할 수 있도록 맞추고, 병합할 때 원래 이름으로 되돌립니다.
- 람다와 익명 클래스를 쓸 수 있습니다. 익명 클래스는 `대상$ReAnalysis$1` 형태의 내부 클래스로 같은 dex에 들어갑니다.
- 필드 초기값은 대상 클래스 생성자의 끝(정적 필드는 정적 초기화 블록의 끝)에서 대입됩니다. 값을 바꾼 필드는 final이 해제됩니다.
- 생성자 자체는 교체할 수 없습니다.
- 다른 클래스에서 쓰는 `static final` 상수는 컴파일 시 값이 이미 들어가 있으므로, 상수 값을 바꿔도 그 필드를 직접 읽는 코드에만 반영됩니다.
- 익명 클래스, 바깥 인스턴스가 필요한 내부 클래스, enum처럼 상속할 수 없는 대상은 대상의 상위 클래스를 상속하고 `@Shadow` 선언으로 멤버를 참조하는 템플릿이 만들어집니다.
- [새 클래스]로 기존 클래스와 같은 이름의 클래스를 만들면 그 클래스를 통째로 교체합니다.

## dex 재생성 방식

| 방식 | 설명 |
|------|------|
| 기본 | 패치한 클래스만 jar에서 dex로 변환하고, 나머지 클래스는 원본 dex 형태로 보존해 D8로 합칩니다. |
| 전체 변환 (설정) | 패치 대상 dex 전체를 jar로 변환한 뒤 다시 dex로 만듭니다. dex2jar가 변환하지 못한 클래스는 결과에서 빠질 수 있습니다. |

패치가 없는 dex는 건드리지 않습니다. D8 결과가 64K 제한을 넘으면 마지막 dex 번호 뒤에 새 dex를 추가하고, minSdk가 21 미만이면 메인 dex 목록을 유지합니다.

## 서명 관리

[서명 관리]에서 기존 키스토어(JKS, PKCS12)를 등록하거나 새 키스토어를 만듭니다.

- 비밀번호는 기본적으로 저장하지 않으며, 서명할 때마다 묻습니다.
- 저장을 선택하면 `~/.reanalysis/secret.key`(소유자만 읽기 가능)로 AES-GCM 암호화해 저장합니다. 같은 계정 권한을 가진 사용자로부터는 보호되지 않으므로 운영 키의 비밀번호는 저장하지 않는 것을 권장합니다.
- APK는 v1, v2, v3로, AAB는 v1(JAR 서명)으로 서명합니다.
- AAB 설치 시 서명 정보를 고르지 않으면 `~/.android/debug.keystore`로 APK 세트에 서명합니다.

## 작업 공간

입력 파일마다 `~/.reanalysis/workspaces/{이름}-{해시}`에 작업 공간을 만듭니다. 위치는 설정에서 바꿀 수 있습니다.

| 폴더 | 내용 |
|------|------|
| `dex` | 추출한 원본 dex |
| `jar` | dex2jar 결과와 컴파일용 클래스패스 |
| `patches` | 패치 소스 (같은 파일을 다시 열면 이어서 작업할 수 있습니다) |
| `build` | 빌드 중간 산출물 |
| `output` | 결과물 (`*-patched-signed.apk` 등) |

## 테스트

단위 테스트와, 실제 APK/AAB로 열기부터 서명까지 확인하는 통합 테스트가 있습니다. 통합 테스트는 입력 파일을 지정하지 않으면 건너뜁니다.

```bash
./gradlew test -Dreanalysis.sampleApk=/path/to/app.apk -Dreanalysis.sampleAab=/path/to/app.aab
```

## 프로젝트 구조

| 패키지 | 역할 |
|--------|------|
| `app` | 진입점, 전역 설정과 저장소 |
| `project` | 입력 패키지, dex 추출, 매니페스트, 작업 공간 |
| `reverse` | jadx 디컴파일, 클래스 색인, 검색, jadx 별칭 |
| `convert` | dex2jar 변환, 컴파일용 클래스패스 |
| `patch` | 패치 소스, 템플릿 생성, 컴파일(`compile`), ASM 병합(`merge`) |
| `build` | D8, 원본 dex 보존, zip 갱신, 정렬, 재패키징 흐름 |
| `sign` | 서명 정보 저장, 키스토어, apksig 서명, 키스토어 생성 |
| `device` | adb, bundletool 설치 |
| `ui` | Swing(FlatLaf, RSyntaxTextArea) 화면 |

`src/vendor/java`에는 수정한 dex2jar, ASM core, zip4j 소스가, `libs`에는 D8(r8), apksig, zipalign-java, ASM 확장 jar가 있습니다. 포함된 오픈소스는 `OPENSOURCE.txt`를 참고하세요.

## 주의 사항

- 분석 대상과 결과물에는 민감정보가 들어 있을 수 있습니다. 결과물과 작업 공간은 소속 조직의 정책에 따라 관리하세요.
- 이 도구로 만든 코드와 결과물은 검토한 뒤 사용하세요.
