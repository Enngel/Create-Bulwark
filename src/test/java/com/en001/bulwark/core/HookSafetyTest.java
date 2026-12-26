package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HookSafetyTest {
    private static final String OWNER = "com/en001/bulwark/core/CoreAssembly";
    private static final String HOLDER = "com/en001/bulwark/core/BulwarkCoreHolder";
    private static final Set<String> HOOKS = Set.of("onProjectileHit", "onBeamHit", "onExplosion");

    @Test
    void hooksNeverRemoveTheShieldInsideTheBaseModIteration() throws Exception {
        ClassNode cn = new ClassNode();
        try (InputStream in = CoreAssembly.class.getResourceAsStream("CoreAssembly.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(cn, 0);
        }
        Deque<MethodNode> todo = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        for (MethodNode m : cn.methods) {
            if (HOOKS.contains(m.name)) {
                todo.add(m);
                seen.add(m.name + m.desc);
            }
        }
        assertTrue(todo.size() >= 3, "hook entry points not found");
        List<String> bad = new ArrayList<>();
        while (!todo.isEmpty()) {
            MethodNode m = todo.poll();
            AbstractInsnNode prev = null;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() >= 0) {
                    if (insn instanceof MethodInsnNode call) {
                        if (call.owner.equals(HOLDER) && call.name.equals("bulwark$deactivate")) {
                            bad.add(m.name + " calls bulwark$deactivate");
                        }
                        if (call.owner.equals(OWNER) && call.name.equals("collapse")) {
                            boolean deferred = call.desc.endsWith("Ljava/lang/String;Z)V")
                                    && prev != null && prev.getOpcode() == Opcodes.ICONST_0;
                            if (!deferred) {
                                bad.add(m.name + " calls collapse without deactivateNow=false (" + call.desc + ")");
                            }
                        } else if (call.owner.equals(OWNER)) {
                            for (MethodNode next : cn.methods) {
                                if (next.name.equals(call.name) && next.desc.equals(call.desc) && seen.add(next.name + next.desc)) {
                                    todo.add(next);
                                }
                            }
                        }
                    }
                    prev = insn;
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("; ", bad));
        assertTrue(seen.stream().anyMatch(s -> s.startsWith("applyDamage")), "the walk should reach applyDamage: " + seen);
    }
}
