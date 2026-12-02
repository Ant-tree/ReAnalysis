package com.anttree.reanalysis.patch.merge;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 패치 클래스의 필드 초기화 코드를 대상 클래스로 옮긴다.
 * 인스턴스 필드는 대상 클래스 생성자의 마지막에서, 정적 필드는 정적 초기화 블록의 마지막에서 대입된다.
 */
final class InitializerInjector {

    private static final String INSTANCE_INIT = "reanalysis$instanceInit";
    private static final String STATIC_INIT = "reanalysis$staticInit";
    private static final String CONSTRUCTOR = "<init>";
    private static final String CLASS_INIT = "<clinit>";

    private final ClassNode target;

    InitializerInjector(ClassNode target) {
        this.target = target;
    }

    /**
     * @param patch 이름이 대상 클래스로 바뀐 패치 클래스
     * @return 초기화 코드를 옮겼으면 true
     */
    boolean injectInstanceInitializer(ClassNode patch) {
        Optional<MethodNode> constructor = initializingConstructor(patch);
        if (constructor.isEmpty()) {
            return false;
        }
        AbstractInsnNode superCall = constructorCall(constructor.get()).orElse(null);
        if (superCall == null || !hasMeaningfulCode(superCall.getNext())) {
            return false;
        }
        String name = Members.uniqueMethodName(target, INSTANCE_INIT);
        MethodNode initializer = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, name, "()V", null, null);
        copyInstructions(constructor.get(), superCall.getNext(), initializer, false);
        target.methods.add(initializer);
        for (MethodNode targetConstructor : target.methods) {
            if (CONSTRUCTOR.equals(targetConstructor.name) && !delegatesToThis(targetConstructor)) {
                insertBeforeReturns(targetConstructor, () -> {
                    InsnList call = new InsnList();
                    call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    call.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, target.name, name, "()V", false));
                    return call;
                });
            }
        }
        return true;
    }

    /**
     * @param patchClassInit 패치 클래스의 정적 초기화 블록 (없으면 null)
     * @param constants 값을 다시 대입해야 하는 상수 필드
     * @return 초기화 코드를 옮겼으면 true
     */
    boolean injectStaticInitializer(MethodNode patchClassInit, List<FieldNode> constants) {
        boolean hasClassInit = patchClassInit != null && hasMeaningfulCode(patchClassInit.instructions.getFirst());
        if (!hasClassInit && constants.isEmpty()) {
            return false;
        }
        String name = Members.uniqueMethodName(target, STATIC_INIT);
        MethodNode initializer = new MethodNode(
                Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                name,
                "()V",
                null,
                null
        );
        for (FieldNode constant : constants) {
            initializer.instructions.add(new LdcInsnNode(constant.value));
            initializer.instructions.add(new FieldInsnNode(Opcodes.PUTSTATIC, target.name, constant.name, constant.desc));
        }
        if (hasClassInit) {
            copyInstructions(patchClassInit, patchClassInit.instructions.getFirst(), initializer, true);
        } else {
            initializer.instructions.add(new InsnNode(Opcodes.RETURN));
            initializer.maxStack = 2;
        }
        target.methods.add(initializer);
        insertBeforeReturns(classInitializer(), () -> {
            InsnList call = new InsnList();
            call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, target.name, name, "()V", false));
            return call;
        });
        return true;
    }

    private MethodNode classInitializer() {
        return Members.method(target, CLASS_INIT, "()V").orElseGet(() -> {
            MethodNode created = new MethodNode(Opcodes.ACC_STATIC, CLASS_INIT, "()V", null, null);
            created.instructions.add(new InsnNode(Opcodes.RETURN));
            target.methods.add(created);
            return created;
        });
    }

    /**
     * 템플릿이 만드는 인자 없는 생성자를 우선 선택한다.
     * 패치 클래스가 대상 클래스를 상속하면 상위 생성자 호출과 this(...) 호출의 소유 클래스가 같으므로 위임 여부는 따지지 않는다.
     */
    private static Optional<MethodNode> initializingConstructor(ClassNode patch) {
        List<MethodNode> candidates = new ArrayList<>();
        for (MethodNode method : patch.methods) {
            if (CONSTRUCTOR.equals(method.name)) {
                candidates.add(method);
            }
        }
        return candidates.stream()
                .filter(method -> "()V".equals(method.desc))
                .findFirst()
                .or(() -> candidates.stream().findFirst());
    }

    private boolean delegatesToThis(MethodNode constructor) {
        return delegatesTo(constructor, target.name);
    }

    private static boolean delegatesTo(MethodNode constructor, String owner) {
        return constructorCall(constructor)
                .map(call -> owner.equals(((MethodInsnNode) call).owner))
                .orElse(false);
    }

    /**
     * 생성자 안에서 this를 초기화하는 super(...) 또는 this(...) 호출을 찾는다.
     * 인자를 만드느라 생성한 다른 객체의 생성자 호출은 NEW 개수로 걸러낸다.
     */
    private static Optional<AbstractInsnNode> constructorCall(MethodNode constructor) {
        int pendingNew = 0;
        for (AbstractInsnNode insn = constructor.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.NEW && insn instanceof TypeInsnNode) {
                pendingNew++;
            } else if (insn.getOpcode() == Opcodes.INVOKESPECIAL && CONSTRUCTOR.equals(((MethodInsnNode) insn).name)) {
                if (pendingNew == 0) {
                    return Optional.of(insn);
                }
                pendingNew--;
            }
        }
        return Optional.empty();
    }

    private static boolean hasMeaningfulCode(AbstractInsnNode from) {
        for (AbstractInsnNode insn = from; insn != null; insn = insn.getNext()) {
            boolean marker = insn instanceof LabelNode || insn instanceof LineNumberNode || insn instanceof FrameNode;
            if (!marker && insn.getOpcode() != Opcodes.RETURN) {
                return true;
            }
        }
        return false;
    }

    /**
     * from부터 끝까지의 명령어를 복사한다. 생성자에서 옮긴 코드는 시작 프레임이 달라지므로 프레임 정보를 버린다.
     */
    private static void copyInstructions(
            MethodNode source,
            AbstractInsnNode from,
            MethodNode destination,
            boolean keepFrames
    ) {
        Map<LabelNode, LabelNode> labels = new HashMap<>();
        for (AbstractInsnNode insn = source.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LabelNode) {
                labels.put((LabelNode) insn, new LabelNode());
            }
        }
        List<LabelNode> copiedLabels = new ArrayList<>();
        for (AbstractInsnNode insn = from; insn != null; insn = insn.getNext()) {
            if (insn instanceof FrameNode && !keepFrames) {
                continue;
            }
            if (insn instanceof LineNumberNode && !copiedLabels.contains(((LineNumberNode) insn).start)) {
                continue;
            }
            if (insn instanceof LabelNode) {
                copiedLabels.add((LabelNode) insn);
            }
            destination.instructions.add(insn.clone(labels));
        }
        for (TryCatchBlockNode block : source.tryCatchBlocks) {
            if (copiedLabels.contains(block.start) && copiedLabels.contains(block.end) && copiedLabels.contains(block.handler)) {
                destination.tryCatchBlocks.add(new TryCatchBlockNode(
                        labels.get(block.start),
                        labels.get(block.end),
                        labels.get(block.handler),
                        block.type
                ));
            }
        }
        destination.maxStack = Math.max(source.maxStack, 2);
        destination.maxLocals = Math.max(source.maxLocals, 1);
    }

    private static void insertBeforeReturns(MethodNode method, java.util.function.Supplier<InsnList> call) {
        List<AbstractInsnNode> returns = new ArrayList<>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.RETURN) {
                returns.add(insn);
            }
        }
        for (AbstractInsnNode returnInsn : returns) {
            method.instructions.insertBefore(returnInsn, call.get());
        }
    }
}
