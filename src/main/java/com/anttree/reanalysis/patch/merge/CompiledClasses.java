package com.anttree.reanalysis.patch.merge;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.patch.PatchApi;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 컴파일러 출력 디렉터리의 클래스 파일. 패치 어노테이션 클래스는 제외한다.
 */
final class CompiledClasses {

    private final Map<String, ClassNode> nodes;

    private CompiledClasses(Map<String, ClassNode> nodes) {
        this.nodes = nodes;
    }

    static CompiledClasses load(Path directory) {
        Map<String, ClassNode> nodes = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(directory)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".class")).collect(Collectors.toList())) {
                ClassNode node = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(node, 0);
                if (!PatchApi.isApiClass(node.name)) {
                    nodes.put(node.name, node);
                }
            }
        } catch (IOException e) {
            throw new ReAnalysisException(Messages.get("compiledclasses.read.failed", directory), e);
        }
        return new CompiledClasses(nodes);
    }

    Collection<ClassNode> all() {
        return nodes.values();
    }
}
