package com.anttree.reanalysis.session;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ProgressSink;
import com.anttree.reanalysis.convert.ClassJars;
import com.anttree.reanalysis.patch.PatchRepository;
import com.anttree.reanalysis.project.DexExtractor;
import com.anttree.reanalysis.project.DexFiles;
import com.anttree.reanalysis.project.InputPackage;
import com.anttree.reanalysis.project.ManifestInfo;
import com.anttree.reanalysis.project.ManifestReader;
import com.anttree.reanalysis.project.Workspace;
import com.anttree.reanalysis.reverse.Decompiler;

import java.io.Closeable;
import java.nio.file.Path;

/**
 * 열려 있는 APK/AAB 하나에 대한 분석 상태(추출한 dex, 디컴파일러, 패치, jar 변환 결과).
 */
public final class AnalysisSession implements Closeable {

    private final InputPackage input;
    private final Workspace workspace;
    private final DexFiles dexFiles;
    private final ManifestInfo manifest;
    private final Decompiler decompiler;
    private final PatchRepository patches;
    private ClassJars classJars;

    private AnalysisSession(
            InputPackage input,
            Workspace workspace,
            DexFiles dexFiles,
            ManifestInfo manifest,
            Decompiler decompiler
    ) {
        this.input = input;
        this.workspace = workspace;
        this.dexFiles = dexFiles;
        this.manifest = manifest;
        this.decompiler = decompiler;
        this.patches = new PatchRepository(workspace.patchDirectory());
    }

    public static AnalysisSession open(Path file, Path workspacesRoot, ProgressSink progress) {
        progress.step(Messages.get("analysissession.step.check"));
        InputPackage input = InputPackage.open(file);
        Workspace workspace = Workspace.forPackage(workspacesRoot, input);
        ManifestInfo manifest = new ManifestReader(input).read();
        progress.step(Messages.get("analysissession.step.extract"));
        DexFiles dexFiles = new DexExtractor(input).extractTo(workspace.dexDirectory());
        progress.step(Messages.get("analysissession.step.load"));
        Decompiler decompiler = Decompiler.load(dexFiles);
        AppLog.success(Messages.get(
                "analysissession.opened",
                input.path().getFileName(),
                input.type(),
                manifest.packageName(),
                String.valueOf(manifest.minSdkVersion()),
                dexFiles.size(),
                decompiler.catalog().size()
        ));
        AppLog.info(Messages.get("analysissession.workspace", workspace.root()));
        return new AnalysisSession(input, workspace, dexFiles, manifest, decompiler);
    }

    public InputPackage input() {
        return input;
    }

    public Workspace workspace() {
        return workspace;
    }

    public DexFiles dexFiles() {
        return dexFiles;
    }

    public ManifestInfo manifest() {
        return manifest;
    }

    public Decompiler decompiler() {
        return decompiler;
    }

    public PatchRepository patches() {
        return patches;
    }

    /**
     * dex2jar 변환 결과. 처음 요청할 때 변환하고, 이후에는 작업 공간에 남은 결과를 재사용한다.
     */
    public synchronized ClassJars classJars(ProgressSink progress) {
        if (classJars == null) {
            classJars = ClassJars.convertAll(dexFiles, workspace.jarDirectory(), progress);
        }
        return classJars;
    }

    @Override
    public void close() {
        decompiler.close();
    }
}
