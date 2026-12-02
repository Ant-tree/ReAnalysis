package com.anttree.reanalysis.patch.merge;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.Optional;

/**
 * 패치 클래스가 대상 클래스를 상속해 컴파일된 경우의 호출을 대상 클래스 기준으로 바로잡는다.
 * <ul>
 *   <li>super.method(): 컴파일 시에는 대상 클래스를 가리키므로 대상 클래스의 상위 클래스로 바꾼다.</li>
 *   <li>private 메서드 호출: 컴파일용 사본에서 private을 풀어 invokevirtual이 되었으므로 invokespecial로 되돌린다.</li>
 * </ul>
 */
final class CallSiteFixer {

    private final ClassNode target;

    CallSiteFixer(ClassNode target) {
        this.target = target;
    }

    void fix() {
        for (MethodNode method : target.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode && target.name.equals(((MethodInsnNode) insn).owner)) {
                    fixCall((MethodInsnNode) insn);
                }
            }
        }
    }

    private void fixCall(MethodInsnNode call) {
        if ("<init>".equals(call.name)) {
            return;
        }
        boolean privateMethod = declaredMethod(call).map(method -> (method.access & Opcodes.ACC_PRIVATE) != 0).orElse(false);
        if (call.getOpcode() == Opcodes.INVOKESPECIAL && !privateMethod && target.superName != null) {
            call.owner = target.superName;
        } else if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && privateMethod) {
            call.setOpcode(Opcodes.INVOKESPECIAL);
        }
    }

    private Optional<MethodNode> declaredMethod(MethodInsnNode call) {
        return Members.method(target, call.name, call.desc);
    }
}
