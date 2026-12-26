package com.en001.bulwark.compat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MixinSignatureTest {
    private static final BulwarkMixinPlugin.ClassSource GAME = BulwarkMixinPlugin.classes;

    @AfterEach
    void restore() {
        BulwarkMixinPlugin.classes = GAME;
    }

    private static ClassNode fromClasspath(String internalName) throws Exception {
        try (InputStream in = MixinSignatureTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new ClassNotFoundException(internalName);
            }
            ClassNode n = new ClassNode();
            new ClassReader(in).accept(n, ClassReader.SKIP_CODE);
            return n;
        }
    }

    private static java.util.List<String> configuredMixins() throws Exception {
        String cfg;
        try (InputStream in = MixinSignatureTest.class.getClassLoader().getResourceAsStream("create_bulwark.mixins.json")) {
            assertNotNull(in);
            cfg = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        var json = com.google.gson.JsonParser.parseString(cfg).getAsJsonObject();
        assertTrue(json.get("plugin").getAsString().equals(BulwarkMixinPlugin.class.getName()), "the config names this plugin");
        java.util.List<String> names = new java.util.ArrayList<>();
        for (String key : new String[]{"mixins", "client"}) {
            if (json.has(key)) {
                json.getAsJsonArray(key).forEach(e -> names.add(e.getAsString()));
            }
        }
        return names;
    }

    private static ClassNode mixinClass(String name) throws Exception {
        ClassNode mixin = new ClassNode();
        try (InputStream in = MixinSignatureTest.class.getClassLoader()
                .getResourceAsStream("com/en001/bulwark/mixin/" + name.replace('.', '/') + ".class")) {
            assertNotNull(in, name);
            new ClassReader(in).accept(mixin, ClassReader.SKIP_CODE);
        }
        return mixin;
    }

    @Test
    void noMixinTargetsAnotherShieldMod() throws Exception {
        for (String name : configuredMixins()) {
            assertFalse(name.startsWith("sg."), name + " is a Shield Generators mixin");
            String target = mixinTarget(mixinClass(name));
            assertNotNull(target, name + " names its target");
            assertFalse(target.startsWith("com/anton/"), name + " targets " + target);
        }
    }

    @Test
    void optionalHooksStayOffWithoutTheirMod() {
        BulwarkMixinPlugin.classes = MixinSignatureTest::fromClasspath;
        BulwarkMixinPlugin plugin = new BulwarkMixinPlugin();
        plugin.onLoad("com.en001.bulwark.mixin");
        assertFalse(plugin.verdict("cbc.MissileRackRecursionMixin"),
                "the optional CBC guard must not apply when Enhanced Shells is absent");
        assertFalse(plugin.verdict("riftborne.RiftJumpMixin"), "Riftborne is not on the test classpath");
        assertTrue(plugin.verdict("vanilla.ExplosionDropMixin"), "vanilla mixins are not gated");
    }

    @Test
    void xaeroMapHooksMatchThePacksMaps() throws Exception {
        assertNotNull(fromClasspath("xaero/map/highlight/HighlighterRegistry"), "Xaero's World Map is on the test classpath");
        BulwarkMixinPlugin.classes = MixinSignatureTest::fromClasspath;
        BulwarkMixinPlugin plugin = new BulwarkMixinPlugin();
        plugin.onLoad("com.en001.bulwark.mixin");
        assertTrue(plugin.verdict("xaero.client.WorldMapHighlighterRegistryMixin"));
        assertTrue(plugin.verdict("xaero.client.MinimapHighlighterRegistryMixin"));

        BulwarkMixinPlugin.classes = name -> {
            if (name.startsWith("xaero/")) {
                throw new ClassNotFoundException(name);
            }
            return fromClasspath(name);
        };
        BulwarkMixinPlugin without = new BulwarkMixinPlugin();
        without.onLoad("com.en001.bulwark.mixin");
        assertFalse(without.verdict("xaero.client.WorldMapHighlighterRegistryMixin"));
        assertFalse(without.verdict("xaero.client.MinimapHighlighterRegistryMixin"));
    }

    @Test
    void injectHandlersOnValueMethodsTakeCallbackInfoReturnable() throws Exception {
        int targets = 0;
        for (String name : configuredMixins()) {
            ClassNode mixin = mixinClass(name);
            String target = mixinTarget(mixin);
            ClassNode targetClass;
            try {
                targetClass = fromClasspath(target);
            } catch (ClassNotFoundException absent) {
                continue;
            }
            targets++;
            for (org.objectweb.asm.tree.MethodNode handler : mixin.methods) {
                org.objectweb.asm.tree.AnnotationNode inject = annotation(handler, "Lorg/spongepowered/asm/mixin/injection/Inject;");
                if (inject == null) {
                    continue;
                }
                for (Object m : (java.util.List<?>) value(inject, "method")) {
                    String method = m.toString();
                    String mname = method.contains("(") ? method.substring(0, method.indexOf('(')) : method;
                    boolean returnsValue = targetClass.methods.stream().anyMatch(x -> x.name.equals(mname)
                            && (!method.contains("(") || method.substring(method.indexOf('(')).equals(x.desc))
                            && !x.desc.endsWith(")V"));
                    if (returnsValue) {
                        assertTrue(handler.desc.contains("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;"),
                                name + "." + handler.name + " injects into " + mname + " (returns a value) without CallbackInfoReturnable");
                    }
                }
            }
        }
        assertTrue(targets > 0, "at least the vanilla targets were checked");
    }

    private static String mixinTarget(ClassNode mixin) {
        org.objectweb.asm.tree.AnnotationNode a = annotation(mixin.visibleAnnotations, mixin.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
        if (a == null) {
            return null;
        }
        Object targets = value(a, "targets");
        if (targets instanceof java.util.List<?> l && !l.isEmpty()) {
            return l.get(0).toString().replace('.', '/');
        }
        Object types = value(a, "value");
        if (types instanceof java.util.List<?> l && !l.isEmpty() && l.get(0) instanceof org.objectweb.asm.Type t) {
            return t.getInternalName();
        }
        return null;
    }

    private static org.objectweb.asm.tree.AnnotationNode annotation(org.objectweb.asm.tree.MethodNode m, String desc) {
        return annotation(m.visibleAnnotations, m.invisibleAnnotations, desc);
    }

    private static org.objectweb.asm.tree.AnnotationNode annotation(java.util.List<org.objectweb.asm.tree.AnnotationNode> a,
                                                                    java.util.List<org.objectweb.asm.tree.AnnotationNode> b, String desc) {
        for (java.util.List<org.objectweb.asm.tree.AnnotationNode> l : java.util.Arrays.asList(a, b)) {
            if (l != null) {
                for (org.objectweb.asm.tree.AnnotationNode n : l) {
                    if (n.desc.equals(desc)) {
                        return n;
                    }
                }
            }
        }
        return null;
    }

    private static Object value(org.objectweb.asm.tree.AnnotationNode a, String key) {
        if (a.values == null) {
            return java.util.List.of();
        }
        for (int i = 0; i + 1 < a.values.size(); i += 2) {
            if (key.equals(a.values.get(i))) {
                return a.values.get(i + 1);
            }
        }
        return java.util.List.of();
    }
}
