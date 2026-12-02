package com.anttree.reanalysis.convert;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.project.DexFile;
import com.googlecode.d2j.Method;
import com.googlecode.d2j.dex.DexExceptionHandler;
import com.googlecode.d2j.dex.Dex2jar;
import com.googlecode.d2j.node.DexMethodNode;
import com.googlecode.d2j.reader.BaseDexFileReader;
import com.googlecode.d2j.reader.DexFileReader;
import com.googlecode.d2j.reader.MultiDexFileReader;
import org.objectweb.asm.MethodVisitor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * dex를 jar로 변환한다. AntAPKObfuscator와 같은 dex2jar 설정을 사용한다.
 */
public final class DexToJarConverter {

    private static final int READ_CONFIG = DexFileReader.IGNORE_READ_EXCEPTION | DexFileReader.SKIP_EXCEPTION_CLASS;

    public ConvertedJar convert(DexFile dex, Path jarDirectory) {
        Path jarPath = jarDirectory.resolve(dex.jarName());
        if (isUpToDate(dex.path(), jarPath)) {
            return new ConvertedJar(dex, jarPath, Set.of());
        }
        Set<String> failedClasses = Collections.synchronizedSet(new TreeSet<>());
        try {
            BaseDexFileReader reader = MultiDexFileReader.open(Files.readAllBytes(dex.path()));
            Dex2jar.from(reader, READ_CONFIG)
                    .withExceptionHandler(new FailureCollector(dex, failedClasses))
                    .reUseReg(false)
                    .topoLogicalSort()
                    .skipDebug(true)
                    .optimizeSynchronized(false)
                    .printIR(false)
                    .noCode(false)
                    .skipExceptions(false)
                    .to(jarPath);
        } catch (IOException | RuntimeException e) {
            throw new ReAnalysisException(Messages.get("dextojarconverter.failed", dex.name(), e.getMessage()), e);
        }
        AppLog.info(Messages.get("dextojarconverter.done", dex.name(), jarPath.getFileName()));
        return new ConvertedJar(dex, jarPath, failedClasses);
    }

    private static boolean isUpToDate(Path dexPath, Path jarPath) {
        try {
            return Files.exists(jarPath)
                    && Files.size(jarPath) > 0
                    && Files.getLastModifiedTime(jarPath).compareTo(Files.getLastModifiedTime(dexPath)) >= 0;
        } catch (IOException e) {
            return false;
        }
    }

    private static final class FailureCollector implements DexExceptionHandler {

        private final DexFile dex;
        private final Set<String> failedClasses;

        private FailureCollector(DexFile dex, Set<String> failedClasses) {
            this.dex = dex;
            this.failedClasses = failedClasses;
        }

        @Override
        public void handleFileException(Exception e, String className) {
            failedClasses.add(internalName(className));
            AppLog.warn(Messages.get("dextojarconverter.class.failed", className, dex.name()));
        }

        @Override
        public void handleMethodTranslateException(
                Method method,
                DexMethodNode methodNode,
                MethodVisitor visitor,
                Exception e
        ) {
            failedClasses.add(internalName(method.getOwner()));
            AppLog.warn(Messages.get("dextojarconverter.method.failed", method, dex.name()));
        }

        private static String internalName(String className) {
            if (className.startsWith("L") && className.endsWith(";")) {
                return className.substring(1, className.length() - 1);
            }
            return className.replace('.', '/');
        }
    }
}
