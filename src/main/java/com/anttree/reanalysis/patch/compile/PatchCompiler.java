package com.anttree.reanalysis.patch.compile;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.FileOperations;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.patch.PatchApi;
import com.anttree.reanalysis.patch.PatchSource;
import org.eclipse.jdt.internal.compiler.tool.EclipseCompiler;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 패치 소스를 Java 8 바이트코드로 컴파일한다.
 * JDK의 javac를 우선 사용하고, JRE처럼 javac가 없는 환경에서는 내장 ECJ를 사용한다.
 * 부트 클래스패스는 android.jar와 람다 스텁, 클래스패스는 앱의 dex2jar 결과이다.
 */
public final class PatchCompiler {

    private final List<Path> bootClasspath;
    private final List<Path> classpath;
    private final boolean preferEclipseCompiler;

    public PatchCompiler(List<Path> bootClasspath, List<Path> classpath, boolean preferEclipseCompiler) {
        this.bootClasspath = List.copyOf(bootClasspath);
        this.classpath = List.copyOf(classpath);
        this.preferEclipseCompiler = preferEclipseCompiler;
    }

    public CompilationResult compile(List<PatchSource> sources, Path outputDirectory) {
        if (sources.isEmpty()) {
            throw new ReAnalysisException(Messages.get("patchcompiler.nosource"));
        }
        FileOperations.recreateDirectory(outputDirectory);
        CompilerChoice compiler = chooseCompiler();
        DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
        StringWriter compilerOutput = new StringWriter();
        try (StandardJavaFileManager fileManager = compiler.tool.getStandardFileManager(
                collector,
                Locale.getDefault(),
                StandardCharsets.UTF_8
        )) {
            boolean success = compiler.tool.getTask(
                    compilerOutput,
                    fileManager,
                    collector,
                    compiler.options(outputDirectory),
                    null,
                    compilationUnits(sources)
            ).call();
            logExtraOutput(compilerOutput);
            return new CompilationResult(success, diagnosticsOf(collector), outputDirectory, compiler.name);
        } catch (IOException | RuntimeException e) {
            throw new ReAnalysisException(Messages.get("patchcompiler.failed", e.getMessage()), e);
        }
    }

    private CompilerChoice chooseCompiler() {
        JavaCompiler systemCompiler = ToolProvider.getSystemJavaCompiler();
        if (systemCompiler == null || preferEclipseCompiler) {
            return new CompilerChoice("ECJ", new EclipseCompiler(), false);
        }
        return new CompilerChoice("javac", systemCompiler, true);
    }

    private List<JavaFileObject> compilationUnits(List<PatchSource> sources) {
        List<JavaFileObject> units = new ArrayList<>();
        for (Map.Entry<String, String> api : PatchApi.sources().entrySet()) {
            units.add(new SourceText(PatchApi.PACKAGE + "." + api.getKey(), api.getValue()));
        }
        for (PatchSource source : sources) {
            units.add(new SourceText(source.className(), source.text()));
        }
        return units;
    }

    private List<CompileDiagnostic> diagnosticsOf(DiagnosticCollector<JavaFileObject> collector) {
        return collector.getDiagnostics().stream()
                .filter(diagnostic -> diagnostic.getKind() != Diagnostic.Kind.NOTE)
                .map(diagnostic -> new CompileDiagnostic(
                        diagnostic.getKind() == Diagnostic.Kind.ERROR,
                        diagnostic.getSource() instanceof SourceText ? ((SourceText) diagnostic.getSource()).className : "",
                        diagnostic.getLineNumber(),
                        diagnostic.getMessage(Locale.getDefault())
                ))
                .collect(Collectors.toList());
    }

    private static void logExtraOutput(StringWriter output) {
        String text = output.toString().trim();
        if (!text.isEmpty()) {
            AppLog.info(text);
        }
    }

    private final class CompilerChoice {

        private final String name;
        private final JavaCompiler tool;
        private final boolean javac;

        private CompilerChoice(String name, JavaCompiler tool, boolean javac) {
            this.name = name;
            this.tool = tool;
            this.javac = javac;
        }

        private List<String> options(Path outputDirectory) {
            List<String> options = new ArrayList<>(List.of(
                    "-d", outputDirectory.toString(),
                    "-source", javac ? "8" : "1.8",
                    "-target", javac ? "8" : "1.8",
                    "-bootclasspath", joined(bootClasspath),
                    "-encoding", "UTF-8",
                    "-g",
                    "-proc:none",
                    "-nowarn"
            ));
            if (!classpath.isEmpty()) {
                options.add("-classpath");
                options.add(joined(classpath));
            }
            if (javac) {
                options.add("-Xlint:-options");
            }
            return options;
        }
    }

    private static String joined(List<Path> paths) {
        return paths.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }

    private static final class SourceText extends SimpleJavaFileObject {

        private final String className;
        private final String text;

        private SourceText(String className, String text) {
            super(URI.create("string:///" + className.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
            this.className = className;
            this.text = text;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return text;
        }
    }
}
