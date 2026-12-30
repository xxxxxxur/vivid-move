import javassist.bytecode.AnnotationsAttribute;
import javassist.bytecode.ClassFile;
import javassist.bytecode.ConstPool;
import javassist.bytecode.MethodInfo;
import javassist.bytecode.Opcode;
import javassist.bytecode.ParameterAnnotationsAttribute;
import javassist.bytecode.annotation.Annotation;
import javassist.bytecode.annotation.AnnotationMemberValue;
import javassist.bytecode.annotation.ArrayMemberValue;
import javassist.bytecode.annotation.ClassMemberValue;
import javassist.bytecode.annotation.IntegerMemberValue;
import javassist.bytecode.annotation.MemberValue;
import javassist.bytecode.annotation.StringMemberValue;

import java.io.DataInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

/** Checks enabled mixins against actual unobfuscated game bytecode without starting Minecraft.
 * Run with Java 25: java -cp libs/javassist-3.30.2-GA.jar scripts/VerifyMixinTargets.java
 * <mod.jar> <minecraft.jar> [additional-minecraft.jar ...]. A client smoke test is still required.
 */
public class VerifyMixinTargets {
    private static final String MIXIN = "org.spongepowered.asm.mixin.Mixin";
    private static final String INJECT = "org.spongepowered.asm.mixin.injection.Inject";
    private static final Map<String, ClassFile> GAME = new HashMap<>();
    private static final List<JarFile> GAME_JARS = new ArrayList<>();
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (args.length < 2) throw new IllegalArgumentException("Expected mod.jar and Minecraft JAR(s)");
        for (int i = 1; i < args.length; i++) {
            GAME_JARS.add(new JarFile(args[i]));
        }
        var errors = new ArrayList<String>();
        try (var mod = new JarFile(args[0])) {
            for (var config : mod.stream().filter(e -> e.getName().endsWith(".mixins.json")).toList()) {
                String json = new String(mod.getInputStream(config).readAllBytes(), StandardCharsets.UTF_8);
                var pkg = Pattern.compile("\"package\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
                if (!pkg.find()) throw new IllegalArgumentException("Missing mixin package: " + config.getName());
                var lists = Pattern.compile("\"(?:client|mixins|server)\"\\s*:\\s*\\[([^]]*)]").matcher(json);
                while (lists.find()) {
                    var names = Pattern.compile("\"([^\"]+)\"").matcher(lists.group(1));
                    while (names.find()) {
                        String name = pkg.group(1) + "." + names.group(1);
                        var entry = mod.getJarEntry(name.replace('.', '/') + ".class");
                        if (entry == null) throw new IllegalStateException("Missing enabled mixin: " + name);
                        verify(new ClassFile(new DataInputStream(mod.getInputStream(entry))), errors);
                    }
                }
            }
        }
        for (var jar : GAME_JARS) jar.close();
        if (!errors.isEmpty()) throw new AssertionError(String.join("\n", errors));
        System.out.println("PASS: " + checks + " mixin target/signature/call-site checks in " + args[0]);
    }

    private static ClassFile gameClass(String name) throws Exception {
        if (GAME.containsKey(name)) return GAME.get(name);
        for (var jar : GAME_JARS) {
            var entry = jar.getJarEntry(name.replace('.', '/') + ".class");
            if (entry == null) continue;
            try (var input = new DataInputStream(jar.getInputStream(entry))) {
                var file = new ClassFile(input);
                GAME.put(name, file);
                return file;
            }
        }
        return null;
    }

    private static void verify(ClassFile mixin, List<String> errors) throws Exception {
        Annotation annotation = annotations(mixin.getAttributes()).stream()
                .filter(a -> a.getTypeName().equals(MIXIN)).findFirst().orElseThrow();
        var targets = new ArrayList<String>();
        for (var value : values(annotation.getMemberValue("value"))) {
            targets.add(((ClassMemberValue) value).getValue());
        }
        for (var value : values(annotation.getMemberValue("targets"))) targets.add(string(value));
        for (String name : targets) {
            if (!name.startsWith("net.minecraft.")) continue; // optional third-party integrations
            ClassFile target = gameClass(name);
            if (target == null) {
                boolean pseudo = annotations(mixin.getAttributes()).stream()
                        .anyMatch(a -> a.getTypeName().equals("org.spongepowered.asm.mixin.Pseudo"));
                if (!pseudo) errors.add(mixin.getName() + ": missing target class " + name);
                continue;
            }
            for (MethodInfo handler : mixin.getMethods()) {
                for (Annotation injection : annotations(handler.getAttributes())) {
                    if (injection.getTypeName().equals("org.spongepowered.asm.mixin.gen.Invoker")) {
                        String invoked = string(injection.getMemberValue("value"));
                        checks++;
                        if (target.getMethods().stream().noneMatch(m -> m.getName().equals(invoked)
                                && m.getDescriptor().equals(handler.getDescriptor()))) {
                            errors.add(mixin.getName() + ": missing invoker " + invoked + handler.getDescriptor());
                        }
                    }
                    if (injection.getTypeName().equals("org.spongepowered.asm.mixin.gen.Accessor")) {
                        String field = string(injection.getMemberValue("value"));
                        String methodDescriptor = handler.getDescriptor();
                        String descriptor = methodDescriptor.startsWith("()") ? methodDescriptor.substring(2)
                                : methodDescriptor.substring(1, methodDescriptor.indexOf(')'));
                        checks++;
                        if (target.getFields().stream().noneMatch(f -> f.getName().equals(field)
                                && f.getDescriptor().equals(descriptor))) {
                            errors.add(mixin.getName() + ": missing field " + field + ":" + descriptor);
                        }
                    }
                    MemberValue selectors = injection.getMemberValue("method");
                    if (selectors == null) continue;
                    boolean optional = injection.getMemberValue("require") instanceof IntegerMemberValue n
                            && n.getValue() == 0;
                    String context = mixin.getName() + "#" + handler.getName();
                    for (MemberValue selector : values(selectors)) {
                        String selected = string(selector);
                        var methods = target.getMethods().stream().filter(m ->
                                (m.getAccessFlags() & 0x40) == 0 && (selected.equals(m.getName())
                                || selected.equals(m.getName() + m.getDescriptor()))).toList();
                        checks++;
                        if (methods.isEmpty() && !optional) errors.add(context + ": missing " + name + "#" + selected);
                        for (MethodInfo method : methods) {
                            if (injection.getTypeName().equals(INJECT)) {
                                String desc = handler.getDescriptor();
                                int callback = desc.indexOf("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo");
                                String expected = method.getDescriptor().split("\\)", 2)[0];
                                checks++;
                                if (callback < 0 || (callback != 1
                                        && !argumentsMatch(handler, desc.substring(0, callback), expected))) {
                                    errors.add(context + ": callback arguments disagree with " + method.getDescriptor());
                                }
                            }
                            for (MemberValue at : values(injection.getMemberValue("at"))) {
                                Annotation point = ((AnnotationMemberValue) at).getValue();
                                if (!"INVOKE".equals(string(point.getMemberValue("value")))) continue;
                                String call = string(point.getMemberValue("target"));
                                checks++;
                                if (!hasCall(target, method, call) && !optional) {
                                    errors.add(context + ": missing invocation " + call + " in " + method.getName());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean argumentsMatch(MethodInfo handler, String actual, String expected) {
        var types = Pattern.compile("\\[*L[^;]+;|\\[*[ZBCSIJFD]");
        var actualTypes = types.matcher(actual).results().map(r -> r.group()).toList();
        var expectedTypes = types.matcher(expected).results().map(r -> r.group()).toList();
        if (actualTypes.size() != expectedTypes.size()) return false;
        for (int i = 0; i < actualTypes.size(); i++) {
            if (actualTypes.get(i).equals(expectedTypes.get(i))) continue;
            boolean coerce = false;
            for (var attribute : handler.getAttributes()) {
                if (attribute instanceof ParameterAnnotationsAttribute parameters) {
                    for (var annotation : parameters.getAnnotations()[i]) {
                        coerce |= annotation.getTypeName().equals("org.spongepowered.asm.mixin.injection.Coerce");
                    }
                }
            }
            // The compatibility bridges deliberately receive reference arguments as Object.
            if (!coerce || !actualTypes.get(i).equals("Ljava/lang/Object;")
                    || !(expectedTypes.get(i).startsWith("L") || expectedTypes.get(i).startsWith("["))) return false;
        }
        return true;
    }

    private static boolean hasCall(ClassFile owner, MethodInfo method, String target) throws Exception {
        if (method.getCodeAttribute() == null) return false;
        var code = method.getCodeAttribute().iterator();
        ConstPool pool = owner.getConstPool();
        while (code.hasNext()) {
            int offset = code.next();
            int op = code.byteAt(offset);
            if (op != Opcode.INVOKEVIRTUAL && op != Opcode.INVOKESTATIC
                    && op != Opcode.INVOKESPECIAL && op != Opcode.INVOKEINTERFACE) continue;
            int index = code.u16bitAt(offset + 1);
            boolean iface = pool.getTag(index) == ConstPool.CONST_InterfaceMethodref;
            String type = iface ? pool.getInterfaceMethodrefClassName(index) : pool.getMethodrefClassName(index);
            String name = iface ? pool.getInterfaceMethodrefName(index) : pool.getMethodrefName(index);
            String desc = iface ? pool.getInterfaceMethodrefType(index) : pool.getMethodrefType(index);
            if (target.equals("L" + type.replace('.', '/') + ";" + name + desc)) return true;
        }
        return false;
    }

    private static List<Annotation> annotations(List<?> attributes) {
        var result = new ArrayList<Annotation>();
        for (var attribute : attributes) {
            if (attribute instanceof AnnotationsAttribute a) result.addAll(List.of(a.getAnnotations()));
        }
        return result;
    }

    private static List<MemberValue> values(MemberValue value) {
        if (value == null) return List.of();
        if (value instanceof ArrayMemberValue array) {
            return array.getValue() == null ? List.of() : List.of(array.getValue());
        }
        return List.of(value);
    }

    private static String string(MemberValue value) {
        return value == null ? "" : ((StringMemberValue) value).getValue();
    }
}
