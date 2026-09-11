import com.google.gson.stream.JsonReader;
import me.fengming.vaultpatcher_asm.VaultPatcher;
import me.fengming.vaultpatcher_asm.config.*;
import me.fengming.vaultpatcher_asm.core.patch.ClassPatcher;
import me.fengming.vaultpatcher_asm.core.transformers.VPClassTransformer;
import me.fengming.vaultpatcher_asm.core.utils.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;

public class VerifyCompatibility {
    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static ClassNode read(byte[] data) {
        ClassNode node = new ClassNode();
        new ClassReader(data).accept(node, 0);
        return node;
    }

    static byte[] methodBytes(MethodNode method) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, "Comparison", null, "java/lang/Object", null);
        method.accept(writer);
        writer.visitEnd();
        return writer.toByteArray();
    }

    static List<String> references(ClassNode node) {
        List<String> refs = new ArrayList<>();
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode call) refs.add(call.owner + "." + call.name + call.desc);
                if (i instanceof FieldInsnNode field) refs.add(field.owner + "." + field.name + field.desc);
            }
        }
        return refs;
    }

    static void analyze(ClassNode node) throws AnalyzerException {
        for (MethodNode method : node.methods) {
            if ((method.access & (Opcodes.ACC_NATIVE | Opcodes.ACC_ABSTRACT)) == 0) {
                new Analyzer<>(new BasicVerifier()).analyze(node.name, method);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Path pack = Path.of(args[1]).toAbsolutePath();
        VaultPatcher.mcPath = pack;
        VaultPatcher.platform = Platform.Fabric;
        VaultPatcherConfig.readConfig(pack.resolve("config/vaultpatcher_asm"));
        Utils.debug = VaultPatcherConfig.getDebugMode();
        check(VaultPatcherConfig.getMods().equals(List.of("axiom")), "Module selection was not read by 1.5.3-fix");
        check(VaultPatcherConfig.isEnableClassPatch(), "Class patching disabled");
        check(!VaultPatcherConfig.isLoadAllModules(), "Unexpected global module loading");
        check(VaultPatcherConfig.getDefaultLanguage().equals("zh_cn"), "Wrong default language");
        try (JsonReader reader = new JsonReader(Files.newBufferedReader(pack.resolve("vaultpatcher/modules/axiom.json")))) {
            new VaultPatcherModule("axiom.json").read(reader);
        }
        check(Utils.dynTranslationInfos.isEmpty(), "Unexpected global dynamic translations");
        ClassPatcher.init(pack.resolve("vaultpatcher/patch"));
        check(ClassPatcher.getPatches().keySet().equals(Set.of(BuildLocalizationPatch.OWNER)), "Unexpected active class replacements");
        int literals = 0, concats = 0, classes = 0, methods = 0, animated = 0, presets = 0;
        try (JarFile jar = new JarFile(args[0])) {
            for (var entry : Utils.translationInfoMap.entrySet()) {
                String name = entry.getKey().replace('.', '/');
                var file = jar.getJarEntry(name + ".class");
                check(file != null, "Missing target: " + name);
                byte[] bytes = jar.getInputStream(file).readAllBytes();
                ClassNode original = read(bytes);
                ClassNode transformed = read(bytes);
                new VPClassTransformer(entry.getValue()).accept(transformed);
                check(references(original).equals(references(transformed)), "Translation changed API references: " + name);
                check(original.methods.size() == transformed.methods.size(), "Translation added methods: " + name);
                for (int m = 0; m < original.methods.size(); m++) {
                    AbstractInsnNode[] before = original.methods.get(m).instructions.toArray();
                    AbstractInsnNode[] after = transformed.methods.get(m).instructions.toArray();
                    check(before.length == after.length, "Translation changed instruction count: " + name);
                    for (int n = 0; n < before.length; n++) {
                        if (before[n] instanceof LdcInsnNode a && after[n] instanceof LdcInsnNode b && !Objects.equals(a.cst, b.cst)) {
                            literals++;
                            if (name.endsWith("/AnimatedRebuildWindow")) animated++;
                            if (name.endsWith("/ScriptBrushPresets")) presets++;
                        }
                        if (before[n] instanceof InvokeDynamicInsnNode a && after[n] instanceof InvokeDynamicInsnNode b && !Arrays.equals(a.bsmArgs, b.bsmArgs)) concats++;
                        if (name.endsWith("/AnimatedRebuildWindow") && before[n] instanceof LdcInsnNode a && after[n] instanceof LdcInsnNode b
                                && a.cst instanceof String s && !s.startsWith("###") && Objects.equals(a.cst, b.cst)) {
                            System.out.println("Untranslated animated string: " + s + "; first code point=" + Integer.toHexString(s.codePointAt(0)));
                        }
                    }
                }
                ClassWriter writer = new ClassWriter(0);
                transformed.accept(writer);
                analyze(read(writer.toByteArray()));
                methods += transformed.methods.size();
                classes++;
            }
            check(animated == 18, "Expected 18 animated rebuild strings, got " + animated);
            check(presets == 7, "Expected 7 moved script presets, got " + presets);
            ClassNode original = read(jar.getInputStream(jar.getJarEntry(BuildLocalizationPatch.OWNER + ".class")).readAllBytes());
            ClassNode patch = ClassPatcher.patch(BuildLocalizationPatch.OWNER);
            check(original.version == patch.version, "Patch bytecode version differs");
            for (MethodNode method : original.methods) {
                if (method.name.equals("fetchUpdateCount") || method.name.equals("lambda$languageChanged$0")) continue;
                MethodNode unchanged = patch.methods.stream().filter(m -> m.name.equals(method.name) && m.desc.equals(method.desc)).findFirst().orElseThrow();
                check(Arrays.equals(methodBytes(method), methodBytes(unchanged)), "Unexpected loader change: " + method.name);
            }
            check(patch.methods.size() == original.methods.size() - 1, "Unexpected loader method count");
            List<String> refs = references(patch);
            check(refs.stream().noneMatch(r -> r.startsWith("java/net/")), "Patch still accesses network");
            check(refs.stream().noneMatch(r -> r.contains("net/minecraft/class_")), "Patch still uses intermediary mappings");
            check(refs.stream().anyMatch(r -> r.startsWith("net/minecraft/client/Minecraft.getInstance")), "Named Minecraft call missing");
            byte[] patchBytes = Files.readAllBytes(pack.resolve("vaultpatcher/patch/" + BuildLocalizationPatch.OWNER + ".class"));
            check(!new String(patchBytes, java.nio.charset.StandardCharsets.ISO_8859_1).contains("Token "), "Unused upstream credential retained");
            analyze(patch);
        }
        System.out.printf("PASS: official VaultPatcher config/module/patch loading; %d target classes, %d methods analyzed%n", classes, methods);
        System.out.printf("PASS: %d literal replacements, %d concatenated replacements; animated=%d, moved presets=%d%n", literals, concats, animated, presets);
        System.out.println("PASS: 6.0.5 loader APIs/parser preserved; no legacy mappings or network calls in patch");
        System.out.println("NOT TESTED: Minecraft/Fabric startup, native ImGui rendering and in-game language switching");
    }
}
