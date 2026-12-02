# ReAnalysis

**English** | [한국어](README_ko.md)

ReAnalysis is a desktop tool that reverse-engineers an APK/AAB, replaces app methods and fields with code you write in Java, and then repackages, signs, and installs the result.

- **Analyze**: Uses jadx to show classes per dex, decompiled code, and Smali, with search and go-to-declaration.
- **Patch**: Compiles the Java code you write and merges it into the original classes.
- **Repackage**: Converts dex to jar, merges the code in the jar, converts the jar back to dex with D8, and updates the package archive.
- **Sign and install**: Manages signing profiles, re-signs the output, installs APKs with ADB, and installs AABs on a device with bundletool.

![Repackaging pipeline](pics/pipeline.svg)

## Requirements

| Item | Details |
|------|---------|
| Build | JDK 17 (set as the Gradle toolchain; bytecode and API level target Java 11) |
| Run | Java 11 or later. On a JDK it uses javac; on a JRE it uses the bundled ECJ. |
| Android SDK | Optional. Used to find adb (install), aapt2 (AAB install), zipalign, and the latest android.jar. Without it, the bundled android.jar and zipalign-java are used and installation is not available. |

## Build and run

Build a fat jar that contains every dependency.

```bash
./gradlew jar
```

The output is `build/libs/ReAnalysis-1.0.0.jar`.

```bash
java -jar build/libs/ReAnalysis-1.0.0.jar
```

Pass an APK/AAB path as an argument to open it on startup. During development you can run it directly with Gradle.

```bash
./gradlew run
```

The Gradle wrapper downloads Gradle 8.2 from the `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties`. Change it to match your environment if needed.

## Usage

1. **Open**: Click [Open] on the toolbar or drag a file onto the window. The class list for each dex appears in the tree on the left.
2. **Analyze**: Double-click a class to open its decompiled code.
   - Ctrl (Cmd on macOS) + click or F3: go to declaration
   - Ctrl+F: find in the current tab; Ctrl+Shift+F: search class names, member names, and decompiled code
   - Right-click a class: view Smali, create a patch
3. **Create a patch**: Right-click a method or field in the tree and choose the replace action, or right-click inside the code to replace the method at the cursor. If the class already has a patch, the member is added to that source.
4. **Write code**: Edit the patch source in Java and save with Ctrl+S. [Compile check] reports errors and highlights the lines.
5. **Build**: Choose a signing profile on the toolbar and click [Build]. The output goes to the `output` folder of the workspace.
6. **Install**: Click [Install] and choose a device. If the same app is installed with a different signature, choose to uninstall it first (this deletes the app data).

Use the check boxes in the patch list at the bottom left to choose which patches are included in the build.

## Guide: patching a method

The following example changes `MainActivity.onCreate` so that it writes a log line.

### 1. Open the class and create a replacement patch

Open the APK, type the class name in the filter at the top left, and expand the class. Right-click the method and choose **Patch to replace this method**. You can also right-click inside the decompiled code and choose **Patch to replace the method at the cursor**.

![Open the class and right-click the method](pics/guide/en-1-open.png)

### 2. Check the generated template

A patch source opens in a new tab. The patch class extends the target class, and the `@Replace` method is filled with the decompiled body. The patch also appears in the patch list at the bottom left.

![Generated patch template](pics/guide/en-2-template.png)

### 3. Edit the code and run a compile check

Change the body in Java and save with Ctrl+S. Click **Compile check** on the toolbar. Lines with errors are highlighted in red and the errors are shown in the log.

![Compile error highlighted](pics/guide/en-3-error.png)

### 4. Fix the error and build

After fixing the error, choose a signing profile on the toolbar and click **Build**. The log shows the merge, dex rebuild, package update, and signing steps, and the signed APK is written to the `output` folder of the workspace. Click **Install** to install it on a connected device.

![Build complete](pics/guide/en-4-build.png)

## Language

The UI, logs, error messages, and the comments in newly created patch templates are available in English and Korean. Choose System default, Korean, or English under Language in [Settings]; the change applies after a restart. System default uses Korean when the operating system language is Korean and English otherwise.

Messages are stored in UTF-8 properties files under `src/main/resources/i18n`. `ui_*` holds UI strings and `core_*` holds other logs and error messages. Both language files must have the same keys.

## Writing patches

When you replace a method, a template like the following is created and the body is filled with the decompiled code.

```java
package com.example.app;

import android.os.Bundle;
import com.anttree.reanalysis.patch.api.Add;
import com.anttree.reanalysis.patch.api.Patch;
import com.anttree.reanalysis.patch.api.Replace;

@Patch("com.example.app.MainActivity")
public abstract class MainActivity_Patch extends MainActivity {

    // Constructor for compilation only (not merged)
    MainActivity_Patch() {
        super();
    }

    @Replace
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);          // calls the superclass method of MainActivity
        android.util.Log.d("Patch", "onCreate: " + secretToken);  // private fields are accessible directly
        showBanner();
    }

    @Add
    private void showBanner() {
        new Thread(() -> android.util.Log.d("Patch", "banner")).start();
    }

    @Add
    private int retryCount = 3;          // assigned at the end of the target constructors
}
```

| Annotation | Meaning |
|------------|---------|
| `@Patch("target class")` | Put on the patch class. Write inner classes as `Outer$Inner` and default-package classes as `j3` or `defpackage.j3`. |
| `@Replace` | Replaces the body of the method, or the value of the field, with the same name and signature. |
| `@Add` | Adds a new method or field. |
| `@Shadow` | Declares a target class member for reference only. It is not merged. |
| `@TargetDex("classes2.dex")` | Selects the dex for a class created with [New class]. |

Notes:

- The patch class extends the target class. The target's private and final modifiers are opened only during compilation, so you can use private members directly and pass `this` as the target type. The merged result keeps the original access modifiers.
- `super.method()` calls the method of the target class's superclass.
- You can use the names that jadx shows: default-package classes (`defpackage.j3`), aliases for member names that are not valid Java identifiers (for example Kotlin `getLambda-3` shown as `m6024getLambda3`), and synthetic methods such as Kotlin `$default`. They are adjusted for compilation and restored to the original names when merged.
- Lambdas and anonymous classes are supported. Anonymous classes become inner classes named like `Target$ReAnalysis$1` in the same dex.
- Field initial values are assigned at the end of the target constructors (at the end of the static initializer for static fields). Fields whose values are replaced are no longer final.
- Constructors themselves cannot be replaced.
- `static final` constants used by other classes are already inlined at compile time, so changing a constant only affects code that reads the field directly.
- Targets that cannot be extended, such as anonymous classes, inner classes that need an outer instance, and enums, get a template that extends the target's superclass and refers to members through `@Shadow` declarations.
- Creating a class with [New class] that has the same name as an existing class replaces that class entirely.

## How dex files are rebuilt

| Mode | Description |
|------|-------------|
| Default | Converts only the patched classes from jar to dex, keeps the remaining classes in their original dex form, and merges them with D8. |
| Full conversion (Settings) | Converts the whole target dex to jar and back to dex. Classes that dex2jar fails to convert may be missing from the result. |

Dex files without patches are left untouched. If the D8 output exceeds the 64K limit, new dex files are added after the last dex number. If minSdk is below 21, the main dex list is preserved.

## Signing

In [Signing], register an existing keystore (JKS, PKCS12) or create a new one.

- Passwords are not saved by default; you are asked every time you sign.
- If you choose to save them, they are encrypted with AES-GCM using `~/.reanalysis/secret.key` (readable by the owner only). This does not protect against users with the same account privileges, so do not save passwords for production keys.
- APKs are signed with v1, v2, and v3; AABs are signed with v1 (JAR signing).
- When installing an AAB without a selected signing profile, the APK set is signed with `~/.android/debug.keystore`.

## Workspace

A workspace is created for each input file at `~/.reanalysis/workspaces/{name}-{hash}`. The location can be changed in Settings.

| Folder | Contents |
|--------|----------|
| `dex` | Extracted original dex files |
| `jar` | dex2jar output and the compile classpath |
| `patches` | Patch sources (reopen the same file to continue working) |
| `build` | Intermediate build output |
| `output` | Results (`*-patched-signed.apk`, and so on) |

## Tests

There are unit tests and integration tests that cover opening through signing with a real APK/AAB. The integration tests are skipped when no input file is given.

```bash
./gradlew test -Dreanalysis.sampleApk=/path/to/app.apk -Dreanalysis.sampleAab=/path/to/app.aab
```

## Project structure

| Package | Role |
|---------|------|
| `app` | Entry point, global settings and stores |
| `project` | Input package, dex extraction, manifest, workspace |
| `reverse` | jadx decompilation, class index, search, jadx aliases |
| `convert` | dex2jar conversion, compile classpath |
| `patch` | Patch sources, template generation, compilation (`compile`), ASM merging (`merge`) |
| `build` | D8, original dex preservation, archive update, alignment, repackaging flow |
| `sign` | Signing profile storage, keystores, apksig signing, keystore creation |
| `device` | adb and bundletool installation |
| `ui` | Swing UI (FlatLaf, RSyntaxTextArea) |

`src/vendor/java` contains customized dex2jar, ASM core, and zip4j sources, and `libs` contains D8 (r8), apksig, zipalign-java, and ASM extension jars. See `OPENSOURCE.txt` for the bundled open source components.

## Notes

- Analyzed packages and outputs may contain sensitive information. Handle the outputs and workspaces according to your organization's policy.
- Review code and outputs produced with this tool before using them.
